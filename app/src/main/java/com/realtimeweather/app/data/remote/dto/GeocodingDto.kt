package com.realtimeweather.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Response of https://geocoding-api.open-meteo.com/v1/search.
 * Note: when nothing matches, the API omits "results" entirely.
 */
@Serializable
data class GeocodingResponse(
    val results: List<GeoResultDto> = emptyList(),
)

@Serializable
data class GeoResultDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val elevation: Double? = null,
    @SerialName("feature_code") val featureCode: String? = null,
    @SerialName("country_code") val countryCode: String? = null,
    val country: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
    val timezone: String? = null,
    val population: Long? = null,
)
