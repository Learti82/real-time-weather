package com.realtimeweather.app.data.repository

import com.realtimeweather.app.core.suspendRunCatching
import com.realtimeweather.app.data.local.CityDao
import com.realtimeweather.app.data.local.CityEntity
import com.realtimeweather.app.data.location.DeviceLocationProvider
import com.realtimeweather.app.data.location.LocationNamer
import com.realtimeweather.app.data.remote.GeocodingApi
import com.realtimeweather.app.data.remote.toPlace
import com.realtimeweather.app.data.settings.SettingsRepository
import com.realtimeweather.app.domain.City
import com.realtimeweather.app.domain.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CityRepository @Inject constructor(
    private val cityDao: CityDao,
    private val geocodingApi: GeocodingApi,
    private val locationProvider: DeviceLocationProvider,
    private val locationNamer: LocationNamer,
    private val settings: SettingsRepository,
) {
    /** Serializes everything that may create the GPS city, so it can never be inserted twice. */
    private val locationMutex = Mutex()

    fun observeCities(): Flow<List<City>> = cityDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun cities(): List<City> = cityDao.getAll().map { it.toDomain() }

    suspend fun search(query: String): Result<List<Place>> = suspendRunCatching {
        geocodingApi.search(query.trim(), count = 15, language = language()).results.map { it.toPlace() }
    }

    /** Adds a city unless one already exists within ~2 km; returns its id. */
    suspend fun addCity(place: Place): Long {
        val existing = cityDao.getAll().firstOrNull {
            !it.isCurrentLocation && LocationNamer.distanceKm(it.latitude, it.longitude, place.latitude, place.longitude) < 2.0
        }
        if (existing != null) return existing.id
        return cityDao.insert(
            CityEntity(
                name = place.name,
                region = place.region,
                country = place.country,
                latitude = place.latitude,
                longitude = place.longitude,
                isCurrentLocation = false,
                sortOrder = cityDao.maxSortOrder() + 1,
            ),
        )
    }

    suspend fun remove(cityId: Long) {
        // Removing the GPS city means "stop following my location" until the user asks again.
        if (cityDao.currentLocation()?.id == cityId) settings.setFollowLocation(false)
        cityDao.delete(cityId)
    }

    /** Moves a saved (non-GPS) city one step up or down in the list. */
    suspend fun move(cityId: Long, up: Boolean) {
        val all = cityDao.getAll()
        val manual = all.filterNot { it.isCurrentLocation }.toMutableList()
        val index = manual.indexOfFirst { it.id == cityId }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in manual.indices) return
        manual.add(target, manual.removeAt(index))
        cityDao.reorder(manual)
    }

    /**
     * First launch: detect the GPS city; if that is impossible, fall back to Peja, Kosovo.
     * Does nothing when cities already exist.
     */
    suspend fun bootstrapIfEmpty() = locationMutex.withLock {
        if (cityDao.count() > 0) return@withLock
        val located = updateCurrentLocationLocked()
        if (located == null && cityDao.count() == 0) {
            cityDao.insert(
                CityEntity(
                    name = DEFAULT_CITY_NAME,
                    region = null,
                    country = DEFAULT_COUNTRY,
                    latitude = DEFAULT_LAT,
                    longitude = DEFAULT_LON,
                    isCurrentLocation = false,
                    sortOrder = 0,
                ),
            )
        }
    }

    /** Explicit user request ("Use my current location"): follow the device location again. */
    suspend fun useCurrentLocation(): Long? {
        settings.setFollowLocation(true)
        return updateCurrentLocation()
    }

    /**
     * Refreshes (or creates) the GPS city. Re-names it only if the device moved more than 3 km.
     * With [allowFreshFix] = false only the last known fix is used (background work).
     * Returns the city id, or null when location is unavailable or not followed.
     */
    suspend fun updateCurrentLocation(allowFreshFix: Boolean = true): Long? =
        locationMutex.withLock { updateCurrentLocationLocked(allowFreshFix) }

    private suspend fun updateCurrentLocationLocked(allowFreshFix: Boolean = true): Long? {
        if (!locationProvider.hasPermission()) return null
        val existing = cityDao.currentLocation()
        if (existing == null && !settings.current().followLocation) return null
        val location = if (allowFreshFix) {
            locationProvider.currentLocation()
        } else {
            locationProvider.currentLocation(maxAgeMs = Long.MAX_VALUE, timeoutMs = 0)
        } ?: return existing?.id
        if (existing != null &&
            LocationNamer.distanceKm(existing.latitude, existing.longitude, location.latitude, location.longitude) < 3.0
        ) {
            return existing.id
        }
        val place = suspendRunCatching { locationNamer.name(location.latitude, location.longitude, language()) }.getOrNull()
        val entity = CityEntity(
            id = existing?.id ?: 0,
            name = place?.name ?: existing?.name ?: "", // blank → UI shows "My location"
            region = place?.region,
            country = place?.country,
            latitude = location.latitude,
            longitude = location.longitude,
            isCurrentLocation = true,
            sortOrder = -1,
        )
        return if (existing == null) cityDao.insert(entity) else entity.id.also { cityDao.update(entity) }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasPermission()

    private fun language(): String = Locale.getDefault().language.ifBlank { "en" }

    companion object {
        const val DEFAULT_CITY_NAME = "Peja"
        const val DEFAULT_COUNTRY = "Kosovo"
        const val DEFAULT_LAT = 42.66
        const val DEFAULT_LON = 20.29
    }
}

fun CityEntity.toDomain() = City(id, name, region, country, latitude, longitude, isCurrentLocation)
