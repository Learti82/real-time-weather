package com.realtimeweather.app.core.format

import kotlin.math.roundToInt

enum class TemperatureUnit { CELSIUS, FAHRENHEIT }

object Units {
    fun convert(celsius: Double, unit: TemperatureUnit): Double = when (unit) {
        TemperatureUnit.CELSIUS -> celsius
        TemperatureUnit.FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0
    }

    /** Rounded number without unit suffix, e.g. "-4". Never returns "-0". */
    fun temperatureValue(celsius: Double, unit: TemperatureUnit): String {
        val rounded = convert(celsius, unit).roundToInt()
        return (if (rounded == 0) 0 else rounded).toString()
    }

    /** e.g. "-4°" */
    fun temperature(celsius: Double?, unit: TemperatureUnit): String =
        if (celsius == null) "--°" else temperatureValue(celsius, unit) + "°"

    fun windSpeed(kmh: Double?): String = if (kmh == null) "--" else kmh.roundToInt().toString()

    fun pressure(hPa: Double?): String = if (hPa == null) "--" else hPa.roundToInt().toString()

    /** Visibility in metres → (value, isKm). */
    fun visibility(metres: Double?): Pair<String, Boolean> = when {
        metres == null -> "--" to true
        metres >= 10_000 -> (metres / 1000).roundToInt().toString() to true
        metres >= 1_000 -> String.format(java.util.Locale.ROOT, "%.1f", metres / 1000) to true
        else -> metres.roundToInt().toString() to false
    }

    fun millimetres(mm: Double?): String =
        if (mm == null) "--" else String.format(java.util.Locale.ROOT, "%.1f", mm)

    fun oneDecimal(v: Double?): String =
        if (v == null) "--" else String.format(java.util.Locale.ROOT, "%.1f", v)
}
