package com.realtimeweather.app.core.weather

import androidx.annotation.StringRes
import com.realtimeweather.app.R

/** European Air Quality Index bands as published by the EEA (0–20 good … >100 extremely poor). */
enum class AqiLevel(val upperBound: Int, @StringRes val label: Int, val color: Long) {
    GOOD(20, R.string.aqi_good, 0xFF50F0E6),
    FAIR(40, R.string.aqi_fair, 0xFF50CCAA),
    MODERATE(60, R.string.aqi_moderate, 0xFFF0E641),
    POOR(80, R.string.aqi_poor, 0xFFFF5050),
    VERY_POOR(100, R.string.aqi_very_poor, 0xFF960032),
    EXTREMELY_POOR(Int.MAX_VALUE, R.string.aqi_extremely_poor, 0xFF7D2181);

    companion object {
        fun from(aqi: Int): AqiLevel = entries.first { aqi <= it.upperBound }
    }
}

/**
 * Pollen level from the highest concentration (grains/m³) of any tracked plant.
 * Thresholds follow common grass-pollen bands: <10 very low, 10–29 low, 30–49 moderate, ≥50 high.
 */
enum class PollenLevel(@StringRes val label: Int) {
    VERY_LOW(R.string.pollen_very_low),
    LOW(R.string.pollen_low),
    MODERATE(R.string.pollen_moderate),
    HIGH(R.string.pollen_high);

    companion object {
        fun from(grainsPerM3: Double): PollenLevel = when {
            grainsPerM3 < 10.0 -> VERY_LOW
            grainsPerM3 < 30.0 -> LOW
            grainsPerM3 < 50.0 -> MODERATE
            else -> HIGH
        }
    }
}

enum class PollenType(@StringRes val label: Int) {
    ALDER(R.string.pollen_alder),
    BIRCH(R.string.pollen_birch),
    GRASS(R.string.pollen_grass),
    MUGWORT(R.string.pollen_mugwort),
    OLIVE(R.string.pollen_olive),
    RAGWEED(R.string.pollen_ragweed),
}

/** WHO UV index categories. */
enum class UvLevel(@StringRes val label: Int) {
    LOW(R.string.uv_low),
    MODERATE(R.string.uv_moderate),
    HIGH(R.string.uv_high),
    VERY_HIGH(R.string.uv_very_high),
    EXTREME(R.string.uv_extreme);

    companion object {
        fun from(uv: Double): UvLevel = when {
            uv < 3.0 -> LOW
            uv < 6.0 -> MODERATE
            uv < 8.0 -> HIGH
            uv < 11.0 -> VERY_HIGH
            else -> EXTREME
        }
    }
}

/** 8-point compass label for a meteorological wind direction (where the wind comes FROM). */
object Compass {
    private val labels = intArrayOf(
        R.string.dir_n, R.string.dir_ne, R.string.dir_e, R.string.dir_se,
        R.string.dir_s, R.string.dir_sw, R.string.dir_w, R.string.dir_nw,
    )

    fun index(degrees: Double): Int = (((degrees % 360 + 360) % 360 + 22.5) / 45.0).toInt() % 8

    @StringRes
    fun label(degrees: Double): Int = labels[index(degrees)]
}
