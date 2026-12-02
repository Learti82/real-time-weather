package com.realtimeweather.app.data.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.realtimeweather.app.data.remote.GeocodingApi
import com.realtimeweather.app.data.remote.toPlace
import com.realtimeweather.app.domain.Place
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Turns GPS coordinates into a city name. Open-Meteo has no reverse-geocoding endpoint, so:
 * 1. ask the platform [Geocoder] (on-device, keyless) for candidate names (town, district, region);
 * 2. search each name with Open-Meteo geocoding and keep the result NEAREST to the coordinates.
 * If no candidate is within [MAX_DISTANCE_KM], the platform name itself is used.
 */
@Singleton
class LocationNamer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val geocodingApi: GeocodingApi,
) {
    suspend fun name(latitude: Double, longitude: Double, language: String): Place? {
        val address = platformAddress(latitude, longitude)
        val candidates = listOfNotNull(
            address?.locality,
            address?.subAdminArea,
            address?.subLocality,
            address?.adminArea,
        ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        for (candidate in candidates) {
            val results = runCatching { geocodingApi.search(candidate, count = 20, language = language).results }
                .getOrNull().orEmpty()
            val nearest = results.minByOrNull { distanceKm(latitude, longitude, it.latitude, it.longitude) }
            if (nearest != null && distanceKm(latitude, longitude, nearest.latitude, nearest.longitude) <= MAX_DISTANCE_KM) {
                return nearest.toPlace()
            }
        }
        val fallbackName = candidates.firstOrNull() ?: return null
        return Place(fallbackName, address?.adminArea, address?.countryName, address?.countryCode, latitude, longitude)
    }

    @Suppress("DEPRECATION")
    private suspend fun platformAddress(latitude: Double, longitude: Double): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return withTimeoutOrNull(8_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    } catch (e: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
                }
            }
        }
    }

    companion object {
        const val MAX_DISTANCE_KM = 40.0

        fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * r * asin(sqrt(a))
        }
    }
}
