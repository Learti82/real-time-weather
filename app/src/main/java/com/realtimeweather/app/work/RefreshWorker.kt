package com.realtimeweather.app.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.realtimeweather.app.core.suspendRunCatching
import com.realtimeweather.app.data.repository.CityRepository
import com.realtimeweather.app.data.repository.WeatherRepository
import com.realtimeweather.app.notify.SevereWeatherNotifier
import com.realtimeweather.app.widget.WidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/** Background refresh of every saved city every 30 minutes (network required). */
@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val cityRepository: CityRepository,
    private val weatherRepository: WeatherRepository,
    private val notifier: SevereWeatherNotifier,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // Background: only the last known fix (no GPS request without background-location permission).
        suspendRunCatching { cityRepository.updateCurrentLocation(allowFreshFix = false) }

        val cities = cityRepository.cities()
        if (cities.isEmpty()) return Result.success()

        var successes = 0
        cities.forEach { city ->
            weatherRepository.refresh(city).onSuccess { cached ->
                successes++
                if (city.id == cities.first().id) notifier.checkAndNotify(city, cached.bundle)
            }
        }
        WidgetUpdater.updateAll(applicationContext)
        return if (successes > 0 || runAttemptCount >= 3) Result.success() else Result.retry()
    }

    companion object {
        private const val UNIQUE_NAME = "weather-refresh"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
