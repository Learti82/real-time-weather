package com.realtimeweather.app.data.remote

import com.realtimeweather.app.data.remote.dto.AirQualityResponse
import com.realtimeweather.app.data.remote.dto.ForecastResponse
import com.realtimeweather.app.data.remote.dto.GeocodingResponse
import retrofit2.http.GET
import retrofit2.http.Query

/** https://api.open-meteo.com/v1/forecast — free, no API key. */
interface ForecastApi {
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = CURRENT,
        @Query("hourly") hourly: String = HOURLY,
        @Query("daily") daily: String = DAILY,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 16,
        @Query("wind_speed_unit") windSpeedUnit: String = "kmh",
        @Query("temperature_unit") temperatureUnit: String = "celsius",
    ): ForecastResponse

    companion object {
        const val BASE_URL = "https://api.open-meteo.com/"
        const val CURRENT = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day," +
            "precipitation,weather_code,cloud_cover,pressure_msl,wind_speed_10m," +
            "wind_direction_10m,wind_gusts_10m,visibility,uv_index"
        const val HOURLY = "temperature_2m,weather_code,precipitation_probability,is_day,wind_gusts_10m"
        const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset," +
            "precipitation_probability_max,precipitation_sum,uv_index_max,wind_gusts_10m_max"
    }
}

/** https://air-quality-api.open-meteo.com/v1/air-quality — European AQI, pollutants and pollen. */
interface AirQualityApi {
    @GET("v1/air-quality")
    suspend fun airQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = CURRENT,
        @Query("hourly") hourly: String = HOURLY,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 1,
    ): AirQualityResponse

    companion object {
        const val BASE_URL = "https://air-quality-api.open-meteo.com/"
        private const val POLLEN = "alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen"
        const val CURRENT = "european_aqi,pm10,pm2_5,ozone,nitrogen_dioxide,$POLLEN"
        const val HOURLY = POLLEN
    }
}

/** https://geocoding-api.open-meteo.com/v1/search — city search. */
interface GeocodingApi {
    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 10,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json",
    ): GeocodingResponse

    companion object {
        const val BASE_URL = "https://geocoding-api.open-meteo.com/"
    }
}
