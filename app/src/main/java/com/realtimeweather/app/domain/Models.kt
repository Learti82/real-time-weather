package com.realtimeweather.app.domain

import kotlinx.serialization.Serializable

/** A saved place. */
data class City(
    val id: Long,
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean,
)

/** A geocoding search hit. */
data class Place(
    val name: String,
    val region: String?,
    val country: String?,
    val countryCode: String?,
    val latitude: Double,
    val longitude: Double,
)

/**
 * Everything shown for one city. Serialized to JSON and stored in Room as the offline cache.
 * Times are local to the city (ISO-8601 without zone), temperatures in °C, wind in km/h.
 */
@Serializable
data class WeatherBundle(
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val utcOffsetSeconds: Int,
    val current: CurrentConditions,
    val hourly: List<HourlyPoint>,
    val daily: List<DailyPoint>,
    val airQuality: AirQuality? = null,
)

@Serializable
data class CurrentConditions(
    val time: String,
    val temperature: Double,
    val apparentTemperature: Double?,
    val humidity: Int?,
    val isDay: Boolean,
    val precipitation: Double?,
    val weatherCode: Int,
    val cloudCover: Int?,
    val pressureMsl: Double?,
    val windSpeed: Double?,
    val windDirection: Double?,
    val windGusts: Double?,
    val visibility: Double?,
    val uvIndex: Double?,
)

@Serializable
data class HourlyPoint(
    val time: String,
    val temperature: Double,
    val weatherCode: Int,
    val precipitationProbability: Int?,
    val isDay: Boolean,
    val windGusts: Double? = null,
)

@Serializable
data class DailyPoint(
    val date: String,
    val weatherCode: Int,
    val temperatureMax: Double,
    val temperatureMin: Double,
    val sunrise: String?,
    val sunset: String?,
    val precipitationProbabilityMax: Int?,
    val precipitationSum: Double?,
    val uvIndexMax: Double?,
    val windGustsMax: Double? = null,
)

@Serializable
data class AirQuality(
    val europeanAqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val ozone: Double?,
    val nitrogenDioxide: Double?,
    val pollen: Pollen?,
)

/** Peak pollen concentration today (grains/m³) per plant; null when not covered (outside Europe). */
@Serializable
data class Pollen(
    val alder: Double?,
    val birch: Double?,
    val grass: Double?,
    val mugwort: Double?,
    val olive: Double?,
    val ragweed: Double?,
)

/** Cached weather plus when it was fetched (epoch millis). */
data class CachedWeather(
    val cityId: Long,
    val bundle: WeatherBundle,
    val fetchedAt: Long,
)
