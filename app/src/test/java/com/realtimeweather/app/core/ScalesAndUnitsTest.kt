package com.realtimeweather.app.core

import com.realtimeweather.app.R
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.core.format.Units
import com.realtimeweather.app.core.weather.AqiLevel
import com.realtimeweather.app.core.weather.Compass
import com.realtimeweather.app.core.weather.PollenLevel
import com.realtimeweather.app.core.weather.UvLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class ScalesAndUnitsTest {

    @Test
    fun `european AQI bands`() {
        assertEquals(AqiLevel.GOOD, AqiLevel.from(0))
        assertEquals(AqiLevel.GOOD, AqiLevel.from(20))
        assertEquals(AqiLevel.FAIR, AqiLevel.from(21))
        assertEquals(AqiLevel.FAIR, AqiLevel.from(40))
        assertEquals(AqiLevel.MODERATE, AqiLevel.from(41))
        assertEquals(AqiLevel.POOR, AqiLevel.from(61))
        assertEquals(AqiLevel.VERY_POOR, AqiLevel.from(100))
        assertEquals(AqiLevel.EXTREMELY_POOR, AqiLevel.from(101))
        assertEquals(AqiLevel.EXTREMELY_POOR, AqiLevel.from(500))
    }

    @Test
    fun `pollen levels from the highest concentration`() {
        assertEquals(PollenLevel.VERY_LOW, PollenLevel.from(0.0))
        assertEquals(PollenLevel.VERY_LOW, PollenLevel.from(9.9))
        assertEquals(PollenLevel.LOW, PollenLevel.from(10.0))
        assertEquals(PollenLevel.MODERATE, PollenLevel.from(30.0))
        assertEquals(PollenLevel.HIGH, PollenLevel.from(50.0))
        assertEquals(PollenLevel.HIGH, PollenLevel.from(1200.0))
    }

    @Test
    fun `uv categories`() {
        assertEquals(UvLevel.LOW, UvLevel.from(2.9))
        assertEquals(UvLevel.MODERATE, UvLevel.from(3.0))
        assertEquals(UvLevel.HIGH, UvLevel.from(6.0))
        assertEquals(UvLevel.VERY_HIGH, UvLevel.from(8.0))
        assertEquals(UvLevel.EXTREME, UvLevel.from(11.0))
    }

    @Test
    fun `celsius to fahrenheit and rounding`() {
        assertEquals("32", Units.temperatureValue(0.0, TemperatureUnit.FAHRENHEIT))
        assertEquals("-40", Units.temperatureValue(-40.0, TemperatureUnit.FAHRENHEIT))
        assertEquals("212", Units.temperatureValue(100.0, TemperatureUnit.FAHRENHEIT))
        assertEquals("-4", Units.temperatureValue(-4.3, TemperatureUnit.CELSIUS))
        assertEquals("-4°", Units.temperature(-4.3, TemperatureUnit.CELSIUS))
        assertEquals("--°", Units.temperature(null, TemperatureUnit.CELSIUS))
    }

    @Test
    fun `never prints minus zero`() {
        assertEquals("0", Units.temperatureValue(-0.0, TemperatureUnit.CELSIUS))
        assertEquals("0", Units.temperatureValue(-0.4, TemperatureUnit.CELSIUS))
    }

    @Test
    fun `visibility switches between km and metres`() {
        assertEquals("46" to true, Units.visibility(45_720.0))
        assertEquals("2.5" to true, Units.visibility(2_500.0))
        assertEquals("800" to false, Units.visibility(800.0))
    }

    @Test
    fun `compass labels for wind directions`() {
        assertEquals(R.string.dir_n, Compass.label(0.0))
        assertEquals(R.string.dir_n, Compass.label(350.0))
        assertEquals(R.string.dir_ne, Compass.label(45.0))
        assertEquals(R.string.dir_sw, Compass.label(246.0))
        assertEquals(R.string.dir_w, Compass.label(270.0))
        assertEquals(R.string.dir_n, Compass.label(-10.0))
    }
}
