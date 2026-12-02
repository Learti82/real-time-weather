package com.realtimeweather.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Response of https://air-quality-api.open-meteo.com/v1/air-quality. */
@Serializable
data class AirQualityResponse(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String? = null,
    val current: AirQualityCurrentDto? = null,
    val hourly: PollenHourlyDto? = null,
)

@Serializable
data class AirQualityCurrentDto(
    val time: String? = null,
    @SerialName("european_aqi") val europeanAqi: Double? = null,
    @SerialName("pm10") val pm10: Double? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    @SerialName("ozone") val ozone: Double? = null,
    @SerialName("nitrogen_dioxide") val nitrogenDioxide: Double? = null,
    @SerialName("alder_pollen") val alderPollen: Double? = null,
    @SerialName("birch_pollen") val birchPollen: Double? = null,
    @SerialName("grass_pollen") val grassPollen: Double? = null,
    @SerialName("mugwort_pollen") val mugwortPollen: Double? = null,
    @SerialName("olive_pollen") val olivePollen: Double? = null,
    @SerialName("ragweed_pollen") val ragweedPollen: Double? = null,
)

@Serializable
data class PollenHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("alder_pollen") val alderPollen: List<Double?> = emptyList(),
    @SerialName("birch_pollen") val birchPollen: List<Double?> = emptyList(),
    @SerialName("grass_pollen") val grassPollen: List<Double?> = emptyList(),
    @SerialName("mugwort_pollen") val mugwortPollen: List<Double?> = emptyList(),
    @SerialName("olive_pollen") val olivePollen: List<Double?> = emptyList(),
    @SerialName("ragweed_pollen") val ragweedPollen: List<Double?> = emptyList(),
)
