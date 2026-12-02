package com.realtimeweather.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Location through the platform [LocationManager] only — no Google Play Services dependency.
 */
@Singleton
class DeviceLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val locationManager: LocationManager? = context.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean = locationManager?.let { LocationManagerCompat.isLocationEnabled(it) } ?: false

    /**
     * Returns a recent last-known fix if one exists (< [maxAgeMs]); otherwise asks the best enabled
     * provider for a single fresh fix, waiting at most [timeoutMs]. Null when unavailable.
     */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(maxAgeMs: Long = 10 * 60_000L, timeoutMs: Long = 15_000L): Location? {
        val lm = locationManager ?: return null
        if (!hasPermission()) return null
        val last = lastKnown(lm)
        if (last != null && System.currentTimeMillis() - last.time < maxAgeMs) return last
        if (timeoutMs <= 0 || !LocationManagerCompat.isLocationEnabled(lm)) return last

        val provider = bestProvider(lm) ?: return last
        val fresh = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    LocationManagerCompat.getCurrentLocation(
                        lm, provider, signal, ContextCompat.getMainExecutor(context),
                    ) { location -> if (cont.isActive) cont.resume(location) }
                } catch (e: SecurityException) {
                    if (cont.isActive) cont.resume(null)
                } catch (e: IllegalArgumentException) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        return fresh ?: last
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(lm: LocationManager): Location? = runCatching {
        lm.getProviders(true).mapNotNull { p ->
            runCatching { lm.getLastKnownLocation(p) }.getOrNull()
        }.maxByOrNull { it.time }
    }.getOrNull()

    private fun bestProvider(lm: LocationManager): String? {
        val enabled = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LocationManager.FUSED_PROVIDER in enabled) {
            return LocationManager.FUSED_PROVIDER
        }
        if (LocationManager.NETWORK_PROVIDER in enabled) return LocationManager.NETWORK_PROVIDER
        // Before Android 12 the GPS provider needs the precise-location permission.
        if (LocationManager.GPS_PROVIDER in enabled && (hasFinePermission() || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)) {
            return LocationManager.GPS_PROVIDER
        }
        return null
    }
}
