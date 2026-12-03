package com.realtimeweather.app.domain

import com.realtimeweather.app.core.format.TimeFormat
import com.realtimeweather.app.core.weather.PollenLevel
import com.realtimeweather.app.core.weather.PollenType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** One cell in the hourly strip. */
sealed interface HourlyEntry {
    val time: LocalDateTime

    data class Hour(
        override val time: LocalDateTime,
        val temperature: Double,
        val weatherCode: Int,
        val isDay: Boolean,
        val precipitationProbability: Int?,
        val isNow: Boolean,
    ) : HourlyEntry

    data class SunEvent(
        override val time: LocalDateTime,
        val isSunrise: Boolean,
        /** Interpolated temperature at that minute, used to keep the temperature curve continuous. */
        val temperature: Double,
    ) : HourlyEntry
}

object Timeline {

    /**
     * Builds "Now" + the next [hours] hours. Sunrise/sunset markers are inserted at their exact
     * minute (e.g. 06:47) between the surrounding hours. The "Now" cell uses the live current
     * conditions rather than the hourly forecast.
     */
    fun hourly(bundle: WeatherBundle, now: LocalDateTime, hours: Int = 24): List<HourlyEntry> {
        val points = bundle.hourly.mapNotNull { p -> TimeFormat.parse(p.time)?.let { it to p } }
        if (points.isEmpty()) return emptyList()

        val startHour = now.truncatedTo(ChronoUnit.HOURS)
        val startIndex = points.indexOfFirst { (t, _) -> !t.isBefore(startHour) }
        if (startIndex < 0) return emptyList()

        val window = points.subList(startIndex, minOf(points.size, startIndex + hours + 1))
        val hourEntries = window.mapIndexed { i, (time, p) ->
            if (i == 0) {
                HourlyEntry.Hour(
                    time = time,
                    temperature = bundle.current.temperature,
                    weatherCode = bundle.current.weatherCode,
                    isDay = bundle.current.isDay,
                    precipitationProbability = p.precipitationProbability,
                    isNow = true,
                )
            } else {
                HourlyEntry.Hour(time, p.temperature, p.weatherCode, p.isDay, p.precipitationProbability, isNow = false)
            }
        }
        val end = hourEntries.last().time

        val sunEvents = bundle.daily.flatMap { d ->
            listOfNotNull(
                TimeFormat.parse(d.sunrise)?.let { it to true },
                TimeFormat.parse(d.sunset)?.let { it to false },
            )
        }.filter { (t, _) -> t.isAfter(now) && !t.isAfter(end) }
            .map { (t, sunrise) -> HourlyEntry.SunEvent(t, sunrise, interpolate(hourEntries, t)) }

        return (hourEntries + sunEvents).sortedWith(
            compareBy<HourlyEntry> { it.time }.thenBy { if (it is HourlyEntry.Hour) 0 else 1 },
        )
    }

    private fun interpolate(hours: List<HourlyEntry.Hour>, t: LocalDateTime): Double {
        val before = hours.lastOrNull { !it.time.isAfter(t) } ?: return hours.first().temperature
        val after = hours.firstOrNull { it.time.isAfter(t) } ?: return before.temperature
        val span = ChronoUnit.MINUTES.between(before.time, after.time).toDouble()
        val f = if (span <= 0) 0.0 else ChronoUnit.MINUTES.between(before.time, t) / span
        return before.temperature + (after.temperature - before.temperature) * f
    }

    /** [days] days starting with the location's "today". */
    fun daily(bundle: WeatherBundle, today: LocalDate, days: Int = 15): List<DailyPoint> {
        val start = bundle.daily.indexOfFirst { runCatching { LocalDate.parse(it.date) }.getOrNull() == today }
            .let { if (it < 0) 0 else it }
        return bundle.daily.drop(start).take(days)
    }

    /** Today's entry (the location's local date), if present. */
    fun today(bundle: WeatherBundle, today: LocalDate): DailyPoint? =
        bundle.daily.firstOrNull { it.date == today.toString() } ?: bundle.daily.firstOrNull()
}

data class PollenSummary(val level: PollenLevel, val dominant: PollenType, val value: Double)

object PollenSummarizer {
    /** Uses the highest value of any plant; null when the location has no pollen data. */
    fun summarize(pollen: Pollen?): PollenSummary? {
        if (pollen == null) return null
        val readings = listOfNotNull(
            pollen.alder?.let { PollenType.ALDER to it },
            pollen.birch?.let { PollenType.BIRCH to it },
            pollen.grass?.let { PollenType.GRASS to it },
            pollen.mugwort?.let { PollenType.MUGWORT to it },
            pollen.olive?.let { PollenType.OLIVE to it },
            pollen.ragweed?.let { PollenType.RAGWEED to it },
        )
        val (type, value) = readings.maxByOrNull { it.second } ?: return null
        return PollenSummary(PollenLevel.from(value), type, value)
    }
}
