package com.realtimeweather.app.data

import com.realtimeweather.app.TestFixtures
import com.realtimeweather.app.data.remote.AirQualityApi
import com.realtimeweather.app.data.remote.ForecastApi
import com.realtimeweather.app.data.remote.GeocodingApi
import com.realtimeweather.app.di.NetworkModule
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import okhttp3.MediaType.Companion.toMediaType

/** Exercises the real Retrofit + kotlinx.serialization wiring against recorded responses. */
class OpenMeteoApiTest {

    private lateinit var server: MockWebServer
    private lateinit var retrofit: Retrofit

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(NetworkModule.provideJson().asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `forecast request asks for current, hourly and 16 daily days in km per h`() = runTest {
        server.enqueue(MockResponse().setBody(TestFixtures.read("forecast_peja.json")))
        val response = retrofit.create(ForecastApi::class.java).forecast(42.66, 20.29)

        val url = server.takeRequest().requestUrl!!
        assertEquals("/v1/forecast", url.encodedPath)
        assertEquals("42.66", url.queryParameter("latitude"))
        assertEquals("20.29", url.queryParameter("longitude"))
        assertEquals("auto", url.queryParameter("timezone"))
        assertEquals("16", url.queryParameter("forecast_days"))
        assertEquals("kmh", url.queryParameter("wind_speed_unit"))
        assertEquals("celsius", url.queryParameter("temperature_unit"))
        val current = url.queryParameter("current")!!.split(",")
        assertTrue(current.containsAll(listOf("temperature_2m", "weather_code", "is_day", "visibility", "uv_index", "pressure_msl")))
        assertTrue(url.queryParameter("daily")!!.split(",").containsAll(listOf("sunrise", "sunset", "precipitation_probability_max")))

        assertEquals(-0.1, response.current!!.temperature!!, 1e-9)
    }

    @Test
    fun `air quality request uses european_aqi and the six pollen types`() = runTest {
        server.enqueue(MockResponse().setBody(TestFixtures.read("air_quality_peja.json")))
        val response = retrofit.create(AirQualityApi::class.java).airQuality(42.66, 20.29)

        val url = server.takeRequest().requestUrl!!
        assertEquals("/v1/air-quality", url.encodedPath)
        val current = url.queryParameter("current")!!.split(",")
        assertTrue(
            current.containsAll(
                listOf(
                    "european_aqi", "pm2_5", "pm10", "ozone", "nitrogen_dioxide",
                    "alder_pollen", "birch_pollen", "grass_pollen", "mugwort_pollen", "olive_pollen", "ragweed_pollen",
                ),
            ),
        )
        assertEquals(41.0, response.current!!.europeanAqi!!, 1e-9)
    }

    @Test
    fun `geocoding search sends the name and language`() = runTest {
        server.enqueue(MockResponse().setBody(TestFixtures.read("geocoding_peja.json")))
        val response = retrofit.create(GeocodingApi::class.java).search("Peja", count = 5, language = "sq")

        val url = server.takeRequest().requestUrl!!
        assertEquals("/v1/search", url.encodedPath)
        assertEquals("Peja", url.queryParameter("name"))
        assertEquals("sq", url.queryParameter("language"))
        assertEquals("5", url.queryParameter("count"))
        assertEquals("Kosovo", response.results.first().country)
    }
}
