package com.realtimeweather.app.data.repository

import android.content.Context
import com.realtimeweather.app.domain.CachedWeather
import com.realtimeweather.app.domain.City
import com.realtimeweather.app.widget.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Refreshes a city and keeps the home-screen widgets in sync with the first city. */
@Singleton
class WeatherRefresher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val weatherRepository: WeatherRepository,
    private val cityRepository: CityRepository,
) {
    suspend fun refresh(city: City): Result<CachedWeather> {
        val result = weatherRepository.refresh(city)
        if (result.isSuccess && cityRepository.cities().firstOrNull()?.id == city.id) {
            WidgetUpdater.updateAll(context)
        }
        return result
    }
}
