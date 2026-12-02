package com.realtimeweather.app.domain

import com.realtimeweather.app.core.format.TimeFormat
import com.realtimeweather.app.core.weather.WeatherCondition
import java.time.LocalDateTime

sealed interface SevereAlert {
    /** Stable key used to avoid repeating the same notification on the same day. */
    val key: String

    data class ExtremeCold(val temperature: Double, val day: String) : SevereAlert {
        override val key = "cold-$day"
    }

    data class StrongGusts(val gustKmh: Double, val day: String) : SevereAlert {
        override val key = "gust-$day"
    }

    data class SevereCondition(val condition: WeatherCondition, val at: LocalDateTime) : SevereAlert {
        override val key = "code-${condition.code}-${at.toLocalDate()}"
    }
}

object SevereWeatherRules {
    const val COLD_THRESHOLD_C = -10.0
    const val GUST_THRESHOLD_KMH = 60.0
    const val LOOKAHEAD_HOURS = 6L

    /** Checks the live conditions and the next [LOOKAHEAD_HOURS] hours. */
    fun evaluate(bundle: WeatherBundle, now: LocalDateTime): List<SevereAlert> {
        val day = now.toLocalDate().toString()
        val upcoming = bundle.hourly.mapNotNull { p -> TimeFormat.parse(p.time)?.let { it to p } }
            .filter { (t, _) -> !t.isBefore(now.minusHours(1)) && !t.isAfter(now.plusHours(LOOKAHEAD_HOURS)) }

        val alerts = mutableListOf<SevereAlert>()

        val minTemp = (listOf(bundle.current.temperature) + upcoming.map { it.second.temperature }).min()
        if (minTemp < COLD_THRESHOLD_C) alerts += SevereAlert.ExtremeCold(minTemp, day)

        val maxGust = (listOfNotNull(bundle.current.windGusts) + upcoming.mapNotNull { it.second.windGusts }).maxOrNull()
        if (maxGust != null && maxGust > GUST_THRESHOLD_KMH) alerts += SevereAlert.StrongGusts(maxGust, day)

        val currentCondition = WeatherCondition.fromCode(bundle.current.weatherCode)
        val severe = if (currentCondition.isSevere) {
            currentCondition to now
        } else {
            upcoming.firstOrNull { WeatherCondition.fromCode(it.second.weatherCode).isSevere }
                ?.let { (t, p) -> WeatherCondition.fromCode(p.weatherCode) to t }
        }
        severe?.let { (condition, at) -> alerts += SevereAlert.SevereCondition(condition, at) }
        return alerts
    }
}
