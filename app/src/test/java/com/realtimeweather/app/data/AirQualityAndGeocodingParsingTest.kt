package com.realtimeweather.app.data

import com.realtimeweather.app.TestFixtures
import com.realtimeweather.app.core.weather.AqiLevel
import com.realtimeweather.app.core.weather.PollenLevel
import com.realtimeweather.app.data.remote.dto.AirQualityResponse
import com.realtimeweather.app.data.remote.toDomain
import com.realtimeweather.app.data.remote.toPlace
import com.realtimeweather.app.domain.Pollen
import com.realtimeweather.app.domain.PollenSummarizer
import com.realtimeweather.app.core.weather.PollenType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AirQualityAndGeocodingParsingTest {

    @Test
    fun `parses european AQI, pollutants and pollen for Peja`() {
        val aq = requireNotNull(TestFixtures.airQualityPeja().toDomain())
        assertEquals(41, aq.europeanAqi)
        assertEquals(AqiLevel.MODERATE, AqiLevel.from(aq.europeanAqi!!))
        assertEquals(16.2, aq.pm25!!, 1e-9)
        assertEquals(17.8, aq.pm10!!, 1e-9)
        assertEquals(81.0, aq.ozone!!, 1e-9)
        assertEquals(6.6, aq.nitrogenDioxide!!, 1e-9)
        val pollen = requireNotNull(aq.pollen) // December: all zero, but present
        assertEquals(0.0, pollen.grass!!, 1e-9)
        assertEquals(PollenLevel.VERY_LOW, PollenSummarizer.summarize(pollen)!!.level)
    }

    @Test
    fun `pollen is absent outside Europe (null values from the API)`() {
        val aq = requireNotNull(TestFixtures.airQualityNewYork().toDomain())
        assertEquals(48, aq.europeanAqi)
        assertNull(aq.pollen)
        assertNull(PollenSummarizer.summarize(aq.pollen))
    }

    @Test
    fun `pollen level uses the highest plant and today's hourly peak`() {
        val raw = """
            {"current":{"european_aqi":12,"grass_pollen":3.0,"birch_pollen":1.0},
             "hourly":{"time":["t1","t2"],"grass_pollen":[3.0,12.0],"birch_pollen":[40.0,35.5],"olive_pollen":[null,null]}}
        """.trimIndent()
        val aq = requireNotNull(TestFixtures.json.decodeFromString(AirQualityResponse.serializer(), raw).toDomain())
        val summary = requireNotNull(PollenSummarizer.summarize(aq.pollen))
        assertEquals(PollenType.BIRCH, summary.dominant)
        assertEquals(40.0, summary.value, 1e-9)
        assertEquals(PollenLevel.MODERATE, summary.level)
        assertNull(aq.pollen!!.olive)

        val high = PollenSummarizer.summarize(Pollen(null, null, 75.0, 2.0, null, null))!!
        assertEquals(PollenLevel.HIGH, high.level)
        assertEquals(PollenType.GRASS, high.dominant)
    }

    @Test
    fun `an empty air quality response maps to null`() {
        val aq = TestFixtures.json.decodeFromString(AirQualityResponse.serializer(), "{}").toDomain()
        assertNull(aq)
    }

    @Test
    fun `parses geocoding results`() {
        val response = TestFixtures.geocoding("geocoding_peja.json")
        assertEquals(5, response.results.size)
        val peja = response.results.first().toPlace()
        assertEquals("Peja", peja.name)
        assertEquals("Kosovo", peja.country)
        assertEquals("XK", peja.countryCode)
        assertEquals("Pec", peja.region)
        assertEquals(42.65913, peja.latitude, 1e-6)
        assertEquals(20.28828, peja.longitude, 1e-6)
        assertNotNull(response.results.first().population)
    }

    @Test
    fun `geocoding with no match has no results key and parses to an empty list`() {
        assertTrue(TestFixtures.read("geocoding_empty.json").contains("generationtime_ms"))
        assertTrue(TestFixtures.geocoding("geocoding_empty.json").results.isEmpty())
    }
}
