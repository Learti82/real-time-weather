package com.realtimeweather.app.widget

import android.content.Context
import androidx.annotation.DrawableRes
import com.realtimeweather.app.R
import com.realtimeweather.app.core.format.TimeFormat
import com.realtimeweather.app.core.format.Units
import com.realtimeweather.app.core.weather.WeatherCondition
import com.realtimeweather.app.core.weather.WeatherVisuals
import com.realtimeweather.app.data.repository.CityRepository
import com.realtimeweather.app.data.repository.WeatherRepository
import com.realtimeweather.app.data.settings.SettingsRepository
import com.realtimeweather.app.domain.HourlyEntry
import com.realtimeweather.app.domain.Timeline
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun cityRepository(): CityRepository
    fun weatherRepository(): WeatherRepository
    fun settingsRepository(): SettingsRepository
}

data class WidgetHour(val label: String, @DrawableRes val icon: Int, val temperature: String)

/** Pre-formatted, localized data for the widgets (first city in the list). */
data class WidgetSnapshot(
    val cityName: String,
    val isCurrentLocation: Boolean,
    val temperature: String,
    val condition: String,
    val minMax: String,
    @DrawableRes val icon: Int,
    @DrawableRes val background: Int,
    val hours: List<WidgetHour>,
)

object WidgetDataLoader {

    suspend fun load(context: Context): WidgetSnapshot? {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val city = entry.cityRepository().cities().firstOrNull() ?: return null
        val cached = entry.weatherRepository().cached(city.id) ?: return null
        val unit = entry.settingsRepository().current().temperatureUnit
        val bundle = cached.bundle
        val now = TimeFormat.nowAt(bundle.timezone, bundle.utcOffsetSeconds)

        val condition = WeatherCondition.fromCode(bundle.current.weatherCode)
        val isDay = bundle.current.isDay
        val today = Timeline.today(bundle, now.toLocalDate())

        val hours = Timeline.hourly(bundle, now, hours = 4)
            .filterIsInstance<HourlyEntry.Hour>()
            .drop(1) // skip "Now"; the big number already shows it
            .take(4)
            .map { h ->
                WidgetHour(
                    label = h.time.format(TimeFormat.HOUR_MINUTE),
                    icon = WeatherCondition.fromCode(h.weatherCode).iconFor(h.isDay).resId,
                    temperature = Units.temperature(h.temperature, unit),
                )
            }

        return WidgetSnapshot(
            cityName = city.name.ifBlank { context.getString(R.string.my_location) },
            isCurrentLocation = city.isCurrentLocation,
            temperature = Units.temperature(bundle.current.temperature, unit),
            condition = context.getString(condition.labelFor(isDay)),
            minMax = today?.let {
                "${Units.temperature(it.temperatureMin, unit)} / ${Units.temperature(it.temperatureMax, unit)}"
            }.orEmpty(),
            icon = condition.iconFor(isDay).resId,
            background = WeatherVisuals.forScene(condition.scene, isDay, condition).widgetBackground,
            hours = hours,
        )
    }
}
