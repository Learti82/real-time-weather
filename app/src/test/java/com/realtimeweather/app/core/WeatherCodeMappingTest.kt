package com.realtimeweather.app.core

import com.realtimeweather.app.core.weather.ParticleEffect
import com.realtimeweather.app.core.weather.WeatherCondition
import com.realtimeweather.app.core.weather.WeatherIcon
import com.realtimeweather.app.core.weather.WeatherScene
import com.realtimeweather.app.core.weather.WeatherVisuals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherCodeMappingTest {

    private val documentedCodes = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99)

    @Test
    fun `every documented WMO code maps to its own condition`() {
        documentedCodes.forEach { code ->
            val condition = WeatherCondition.fromCode(code)
            assertNotEquals("code $code", WeatherCondition.UNKNOWN, condition)
            assertEquals(code, condition.code)
        }
        // And no condition is left without a code (except UNKNOWN).
        assertEquals(documentedCodes.size, WeatherCondition.entries.size - 1)
    }

    @Test
    fun `undocumented or missing codes map to UNKNOWN`() {
        listOf(4, 10, 50, 100, -1, 999).forEach { assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromCode(it)) }
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromCode(null))
    }

    @Test
    fun `scenes group codes into the right visual families`() {
        fun scene(code: Int) = WeatherCondition.fromCode(code).scene
        listOf(0, 1).forEach { assertEquals(WeatherScene.CLEAR, scene(it)) }
        assertEquals(WeatherScene.PARTLY_CLOUDY, scene(2))
        assertEquals(WeatherScene.CLOUDY, scene(3))
        listOf(45, 48).forEach { assertEquals(WeatherScene.FOG, scene(it)) }
        listOf(51, 53, 55).forEach { assertEquals(WeatherScene.DRIZZLE, scene(it)) }
        listOf(56, 57, 66, 67).forEach { assertEquals(WeatherScene.FREEZING_RAIN, scene(it)) }
        listOf(61, 63, 65, 80, 81, 82).forEach { assertEquals(WeatherScene.RAIN, scene(it)) }
        listOf(71, 73, 75, 77, 85, 86).forEach { assertEquals(WeatherScene.SNOW, scene(it)) }
        listOf(95, 96, 99).forEach { assertEquals(WeatherScene.THUNDERSTORM, scene(it)) }
    }

    @Test
    fun `day and night use different icons and labels for clear sky`() {
        val clear = WeatherCondition.fromCode(0)
        assertEquals(WeatherIcon.CLEAR_DAY, clear.iconFor(isDay = true))
        assertEquals(WeatherIcon.CLEAR_NIGHT, clear.iconFor(isDay = false))
        assertNotEquals(clear.labelFor(true), clear.labelFor(false))
        assertEquals(WeatherIcon.PARTLY_CLOUDY_NIGHT, WeatherCondition.fromCode(2).iconFor(false))
        assertEquals(WeatherIcon.SHOWERS_NIGHT, WeatherCondition.fromCode(80).iconFor(false))
        assertEquals(WeatherIcon.THUNDERSTORM, WeatherCondition.fromCode(95).iconFor(false))
    }

    @Test
    fun `precipitation intensity picks heavier icons`() {
        assertEquals(WeatherIcon.RAIN, WeatherCondition.fromCode(61).dayIcon)
        assertEquals(WeatherIcon.HEAVY_RAIN, WeatherCondition.fromCode(65).dayIcon)
        assertEquals(WeatherIcon.HEAVY_RAIN, WeatherCondition.fromCode(82).dayIcon)
        assertEquals(WeatherIcon.SNOW, WeatherCondition.fromCode(71).dayIcon)
        assertEquals(WeatherIcon.HEAVY_SNOW, WeatherCondition.fromCode(75).dayIcon)
        assertEquals(WeatherIcon.HAIL, WeatherCondition.fromCode(99).dayIcon)
    }

    @Test
    fun `severe flag covers heavy precipitation, freezing rain and thunder only`() {
        val severe = WeatherCondition.entries.filter { it.isSevere }.map { it.code }.toSet()
        assertEquals(setOf(65, 67, 75, 82, 86, 95, 96, 99), severe)
    }

    @Test
    fun `gradients follow the spec - blue purple day, navy night, grey-blue rain, pale snow`() {
        val clearDay = WeatherCondition.CLEAR.visualsFor(true)
        val clearNight = WeatherCondition.CLEAR.visualsFor(false)
        assertNotEquals(clearDay.gradient, clearNight.gradient)
        assertEquals(ParticleEffect.SUN_GLOW, clearDay.particles)
        assertEquals(ParticleEffect.STARS, clearNight.particles)
        // Night is darker than day: compare the luminance of the top colour.
        assertTrue(luminance(clearNight.gradient[0]) < luminance(clearDay.gradient[0]))
        // Clear day goes from blue (top) to purple (bottom): red channel rises.
        assertTrue(red(clearDay.gradient[2]) > red(clearDay.gradient[0]))

        assertEquals(ParticleEffect.RAIN, WeatherCondition.RAIN.visualsFor(true).particles)
        assertEquals(ParticleEffect.SNOW, WeatherCondition.SNOW.visualsFor(true).particles)
        assertTrue(WeatherCondition.SNOW.visualsFor(true).isPale)
        assertFalse(WeatherCondition.RAIN.visualsFor(true).isPale)
        assertEquals(ParticleEffect.THUNDER, WeatherCondition.THUNDERSTORM.visualsFor(false).particles)
    }

    @Test
    fun `every scene has a 3-stop gradient and a widget background for day and night`() {
        WeatherScene.entries.forEach { scene ->
            listOf(true, false).forEach { isDay ->
                val v = WeatherVisuals.forScene(scene, isDay)
                assertEquals(3, v.gradient.size)
                assertTrue(v.gradient.all { (it ushr 24) == 0xFFL })
                assertTrue(v.widgetBackground != 0)
                assertEquals(isDay, v.isDay)
            }
        }
        WeatherCondition.entries.forEach { assertTrue(it.intensity in 0f..1f) }
    }

    private fun red(c: Long) = ((c shr 16) and 0xFF).toInt()
    private fun luminance(c: Long): Double =
        0.2126 * ((c shr 16) and 0xFF) + 0.7152 * ((c shr 8) and 0xFF) + 0.0722 * (c and 0xFF)
}
