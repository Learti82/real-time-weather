package com.realtimeweather.app.core.format

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object TimeFormat {
    val HOUR_MINUTE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")

    /** Open-Meteo returns local ISO times without seconds/zone, e.g. "2026-12-02T18:15". */
    fun parse(value: String?): LocalDateTime? = value?.let {
        runCatching { LocalDateTime.parse(it) }.getOrNull()
    }

    /** "Now" at the forecast location, using its IANA zone (falls back to the fixed UTC offset). */
    fun nowAt(timezone: String, utcOffsetSeconds: Int, nowMillis: Long = System.currentTimeMillis()): LocalDateTime {
        val instant = java.time.Instant.ofEpochMilli(nowMillis)
        val zone = runCatching { ZoneId.of(timezone) }.getOrElse { ZoneOffset.ofTotalSeconds(utcOffsetSeconds) }
        return LocalDateTime.ofInstant(instant, zone)
    }
}
