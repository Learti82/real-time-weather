package com.realtimeweather.app.data

import com.realtimeweather.app.TestFixtures
import com.realtimeweather.app.data.remote.ApiFormatException
import com.realtimeweather.app.data.remote.dto.ForecastResponse
import com.realtimeweather.app.data.remote.toDomain
import com.realtimeweather.app.domain.WeatherBundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastParsingTest {

    @Test
    fun `parses the real forecast response`() {
        val dto = TestFixtures.forecast()
        assertEquals("Europe/Belgrade", dto.timezone)
        assertEquals(3600, dto.utcOffsetSeconds)
        assertEquals(42.699295, dto.latitude, 1e-6)

        val c = requireNotNull(dto.current)
        assertEquals("2026-12-02T18:30", c.time)
        assertEquals(-0.1, c.temperature!!, 1e-9)
        assertEquals(-4.3, c.apparentTemperature!!, 1e-9)
        assertEquals(55.0, c.relativeHumidity!!, 1e-9)
        assertEquals(0, c.isDay)
        assertEquals(0, c.weatherCode)
        assertEquals(1034.1, c.pressureMsl!!, 1e-9)
        assertEquals(7.1, c.windSpeed!!, 1e-9)
        assertEquals(246.0, c.windDirection!!, 1e-9)
        assertEquals(13.7, c.windGusts!!, 1e-9)
        assertEquals(45720.0, c.visibility!!, 1e-9)

        val hourly = requireNotNull(dto.hourly)
        assertEquals(16 * 24, hourly.time.size)
        assertEquals(hourly.time.size, hourly.temperature.size)
        assertEquals(hourly.time.size, hourly.windGusts.size)

        val daily = requireNotNull(dto.daily)
        assertEquals(16, daily.time.size)
        assertEquals("2026-12-02T06:50", daily.sunrise[0])
        assertEquals("2026-12-02T16:05", daily.sunset[0])
        assertEquals(67, daily.weatherCode.last())
    }

    @Test
    fun `maps the response to the cached domain model`() {
        val bundle = TestFixtures.forecast().toDomain()
        assertEquals("Europe/Belgrade", bundle.timezone)
        assertFalse(bundle.current.isDay)
        assertEquals(55, bundle.current.humidity)
        assertEquals(0, bundle.current.cloudCover)
        assertEquals(384, bundle.hourly.size)
        assertEquals(16, bundle.daily.size)

        val first = bundle.hourly.first()
        assertEquals("2026-12-02T00:00", first.time)
        assertEquals(-3.6, first.temperature, 1e-9)
        assertEquals(10.8, first.windGusts!!, 1e-9)
        assertFalse(first.isDay)

        val today = bundle.daily.first()
        assertEquals("2026-12-02", today.date)
        assertEquals(0.4, today.temperatureMax, 1e-9)
        assertEquals(-4.3, today.temperatureMin, 1e-9)
        assertEquals(2.55, today.uvIndexMax!!, 1e-9)
        assertEquals(18.0, today.windGustsMax!!, 1e-9)
        assertEquals(80.65, bundle.daily.last().precipitationSum!!, 1e-9)
    }

    @Test
    fun `cached bundle survives a JSON round trip`() {
        val bundle = TestFixtures.bundle()
        val encoded = TestFixtures.json.encodeToString(WeatherBundle.serializer(), bundle)
        assertEquals(bundle, TestFixtures.json.decodeFromString(WeatherBundle.serializer(), encoded))
    }

    @Test
    fun `null values beyond the model horizon are skipped, unknown keys ignored`() {
        val raw = """
            {"latitude":1.0,"longitude":2.0,"utc_offset_seconds":0,"timezone":"GMT","brand_new_field":{"x":1},
             "current":{"time":"2026-01-01T10:00","temperature_2m":5.5,"weather_code":3,"is_day":1},
             "hourly":{"time":["2026-01-01T10:00","2026-01-01T11:00","2026-01-01T12:00"],
                       "temperature_2m":[5.5,null,7.0],"weather_code":[3,3,null],
                       "precipitation_probability":[null,10,20],"is_day":[1,1,1]},
             "daily":{"time":["2026-01-01","2026-01-02"],"weather_code":[3,null],
                      "temperature_2m_max":[8.0,9.0],"temperature_2m_min":[1.0,2.0],
                      "sunrise":["2026-01-01T07:00",null],"sunset":[null,null]}}
        """.trimIndent()
        val bundle = TestFixtures.json.decodeFromString(ForecastResponse.serializer(), raw).toDomain()
        assertEquals(1, bundle.hourly.size) // 11:00 has no temperature, 12:00 no code
        assertNull(bundle.hourly.first().precipitationProbability)
        assertEquals(1, bundle.daily.size)
        assertNull(bundle.daily.first().sunset)
        assertNull(bundle.current.humidity)
        assertTrue(bundle.current.isDay)
    }

    @Test(expected = ApiFormatException::class)
    fun `a response without current conditions is rejected`() {
        val raw = """{"latitude":1.0,"longitude":2.0,"timezone":"GMT"}"""
        TestFixtures.json.decodeFromString(ForecastResponse.serializer(), raw).toDomain()
    }
}
