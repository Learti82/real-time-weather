package com.realtimeweather.app.data.repository

import com.realtimeweather.app.core.suspendRunCatching
import com.realtimeweather.app.data.local.WeatherCacheDao
import com.realtimeweather.app.data.local.WeatherCacheEntity
import com.realtimeweather.app.data.remote.AirQualityApi
import com.realtimeweather.app.data.remote.ForecastApi
import com.realtimeweather.app.data.remote.toDomain
import com.realtimeweather.app.domain.CachedWeather
import com.realtimeweather.app.domain.City
import com.realtimeweather.app.domain.WeatherBundle
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cache-first weather access. The UI always renders what is in Room; [refresh] fetches from
 * Open-Meteo and overwrites the cache. When offline, the previous cache stays visible.
 */
@Singleton
class WeatherRepository @Inject constructor(
    private val forecastApi: ForecastApi,
    private val airQualityApi: AirQualityApi,
    private val cacheDao: WeatherCacheDao,
    private val json: Json,
) {
    fun observeAll(): Flow<Map<Long, CachedWeather>> = cacheDao.observeAll().map { rows ->
        rows.mapNotNull { it.decode() }.associateBy { it.cityId }
    }

    suspend fun cached(cityId: Long): CachedWeather? = cacheDao.get(cityId)?.decode()

    suspend fun refresh(city: City): Result<CachedWeather> = suspendRunCatching {
        coroutineScope {
            val forecast = async { forecastApi.forecast(city.latitude, city.longitude) }
            val air = async {
                suspendRunCatching { airQualityApi.airQuality(city.latitude, city.longitude) }.getOrNull()
            }
            val previous = cached(city.id)
            // Air quality is optional: keep the last known value if that call fails.
            val airQuality = air.await()?.toDomain() ?: previous?.bundle?.airQuality
            val bundle = forecast.await().toDomain(airQuality)
            val now = System.currentTimeMillis()
            cacheDao.upsert(WeatherCacheEntity(city.id, json.encodeToString(WeatherBundle.serializer(), bundle), now))
            CachedWeather(city.id, bundle, now)
        }
    }

    private fun WeatherCacheEntity.decode(): CachedWeather? = runCatching {
        CachedWeather(cityId, json.decodeFromString(WeatherBundle.serializer(), payload), fetchedAt)
    }.getOrNull()
}
