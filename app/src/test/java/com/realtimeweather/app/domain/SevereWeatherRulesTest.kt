package com.realtimeweather.app.domain

import com.realtimeweather.app.TestFixtures
import com.realtimeweather.app.core.weather.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SevereWeatherRulesTest {

    private val base = TestFixtures.bundle()
    private val now = LocalDateTime.of(2026, 12, 2, 12, 0)

    private fun withHour(hour: String, transform: (HourlyPoint) -> HourlyPoint) =
        base.copy(hourly = base.hourly.map { if (it.time == hour) transform(it) else it })

    @Test
    fun `a calm December day raises no alerts`() {
        assertTrue(SevereWeatherRules.evaluate(base, now).isEmpty())
    }

    @Test
    fun `temperature below minus 10 raises an extreme cold alert`() {
        val cold = base.copy(current = base.current.copy(temperature = -12.4))
        val alerts = SevereWeatherRules.evaluate(cold, now)
        assertEquals(listOf(SevereAlert.ExtremeCold(-12.4, "2026-12-02")), alerts)
    }

    @Test
    fun `gusts above 60 kmh within six hours raise a wind alert`() {
        val windy = withHour("2026-12-02T15:00") { it.copy(windGusts = 74.0) }
        val alert = SevereWeatherRules.evaluate(windy, now).single() as SevereAlert.StrongGusts
        assertEquals(74.0, alert.gustKmh, 1e-9)

        val later = withHour("2026-12-02T23:00") { it.copy(windGusts = 90.0) }
        assertTrue(SevereWeatherRules.evaluate(later, now).isEmpty())
    }

    @Test
    fun `heavy rain or thunder codes raise a condition alert`() {
        val stormy = withHour("2026-12-02T14:00") { it.copy(weatherCode = 95) }
        val alert = SevereWeatherRules.evaluate(stormy, now).single() as SevereAlert.SevereCondition
        assertEquals(WeatherCondition.THUNDERSTORM, alert.condition)
        assertEquals(LocalDateTime.of(2026, 12, 2, 14, 0), alert.at)

        val heavyRainNow = base.copy(current = base.current.copy(weatherCode = 65))
        val now65 = SevereWeatherRules.evaluate(heavyRainNow, now).single() as SevereAlert.SevereCondition
        assertEquals(WeatherCondition.RAIN_HEAVY, now65.condition)

        val lightRain = withHour("2026-12-02T14:00") { it.copy(weatherCode = 61) }
        assertTrue(SevereWeatherRules.evaluate(lightRain, now).isEmpty())
    }

    @Test
    fun `alert keys are stable per day so notifications are not repeated`() {
        val cold = base.copy(current = base.current.copy(temperature = -15.0))
        val first = SevereWeatherRules.evaluate(cold, now).single().key
        val second = SevereWeatherRules.evaluate(cold, now.plusHours(3)).single().key
        assertEquals(first, second)
    }
}
