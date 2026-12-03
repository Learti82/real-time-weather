package com.realtimeweather.app

import com.realtimeweather.app.data.remote.dto.AirQualityResponse
import com.realtimeweather.app.data.remote.dto.ForecastResponse
import com.realtimeweather.app.data.remote.dto.GeocodingResponse
import com.realtimeweather.app.data.remote.toDomain
import com.realtimeweather.app.di.NetworkModule
import com.realtimeweather.app.domain.WeatherBundle

/**
 * Real responses captured from Open-Meteo for Peja, Kosovo on 2026-12-02 (and New York for the
 * "no pollen outside Europe" case), using exactly the query parameters the app sends.
 */
object TestFixtures {
    /** Same Json configuration as production. */
    val json = NetworkModule.provideJson()

    fun read(name: String): String =
        requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) { "missing fixture $name" }
            .bufferedReader().use { it.readText() }

    fun forecast(): ForecastResponse = json.decodeFromString(ForecastResponse.serializer(), read("forecast_peja.json"))
    fun airQualityPeja(): AirQualityResponse = json.decodeFromString(AirQualityResponse.serializer(), read("air_quality_peja.json"))
    fun airQualityNewYork(): AirQualityResponse = json.decodeFromString(AirQualityResponse.serializer(), read("air_quality_new_york.json"))
    fun geocoding(name: String): GeocodingResponse = json.decodeFromString(GeocodingResponse.serializer(), read(name))

    fun bundle(): WeatherBundle = forecast().toDomain(airQualityPeja().toDomain())
}
