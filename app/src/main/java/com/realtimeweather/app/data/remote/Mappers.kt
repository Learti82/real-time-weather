package com.realtimeweather.app.data.remote

import com.realtimeweather.app.data.remote.dto.AirQualityResponse
import com.realtimeweather.app.data.remote.dto.ForecastResponse
import com.realtimeweather.app.data.remote.dto.GeoResultDto
import com.realtimeweather.app.domain.AirQuality
import com.realtimeweather.app.domain.CurrentConditions
import com.realtimeweather.app.domain.DailyPoint
import com.realtimeweather.app.domain.HourlyPoint
import com.realtimeweather.app.domain.Place
import com.realtimeweather.app.domain.Pollen
import com.realtimeweather.app.domain.WeatherBundle
import kotlin.math.roundToInt

class ApiFormatException(message: String) : Exception(message)

/** Converts the raw forecast response into the cached domain model. Rows with missing values are skipped. */
fun ForecastResponse.toDomain(airQuality: AirQuality? = null): WeatherBundle {
    val c = current ?: throw ApiFormatException("Forecast response has no 'current' block")
    val temperature = c.temperature ?: throw ApiFormatException("Current temperature missing")

    val hourlyPoints = hourly?.let { h ->
        h.time.indices.mapNotNull { i ->
            val temp = h.temperature.getOrNull(i) ?: return@mapNotNull null
            HourlyPoint(
                time = h.time[i],
                temperature = temp,
                weatherCode = h.weatherCode.getOrNull(i) ?: return@mapNotNull null,
                precipitationProbability = h.precipitationProbability.getOrNull(i),
                isDay = (h.isDay.getOrNull(i) ?: 1) == 1,
                windGusts = h.windGusts.getOrNull(i),
            )
        }
    }.orEmpty()

    val dailyPoints = daily?.let { d ->
        d.time.indices.mapNotNull { i ->
            DailyPoint(
                date = d.time[i],
                weatherCode = d.weatherCode.getOrNull(i) ?: return@mapNotNull null,
                temperatureMax = d.temperatureMax.getOrNull(i) ?: return@mapNotNull null,
                temperatureMin = d.temperatureMin.getOrNull(i) ?: return@mapNotNull null,
                sunrise = d.sunrise.getOrNull(i),
                sunset = d.sunset.getOrNull(i),
                precipitationProbabilityMax = d.precipitationProbabilityMax.getOrNull(i),
                precipitationSum = d.precipitationSum.getOrNull(i),
                uvIndexMax = d.uvIndexMax.getOrNull(i),
                windGustsMax = d.windGustsMax.getOrNull(i),
            )
        }
    }.orEmpty()

    return WeatherBundle(
        latitude = latitude,
        longitude = longitude,
        timezone = timezone,
        utcOffsetSeconds = utcOffsetSeconds,
        current = CurrentConditions(
            time = c.time,
            temperature = temperature,
            apparentTemperature = c.apparentTemperature,
            humidity = c.relativeHumidity?.roundToInt(),
            isDay = (c.isDay ?: 1) == 1,
            precipitation = c.precipitation,
            weatherCode = c.weatherCode ?: -1,
            cloudCover = c.cloudCover?.roundToInt(),
            pressureMsl = c.pressureMsl,
            windSpeed = c.windSpeed,
            windDirection = c.windDirection,
            windGusts = c.windGusts,
            visibility = c.visibility,
            uvIndex = c.uvIndex,
        ),
        hourly = hourlyPoints,
        daily = dailyPoints,
        airQuality = airQuality,
    )
}

/**
 * Air quality + pollen. Pollen per plant is the peak of today's hourly values (falls back to the
 * current value), so the pill reflects the worst part of the day.
 */
fun AirQualityResponse.toDomain(): AirQuality? {
    val c = current
    val h = hourly
    fun peak(currentValue: Double?, hourlyValues: List<Double?>?): Double? {
        val values = (hourlyValues.orEmpty() + currentValue).filterNotNull()
        return values.maxOrNull()
    }
    val pollen = Pollen(
        alder = peak(c?.alderPollen, h?.alderPollen),
        birch = peak(c?.birchPollen, h?.birchPollen),
        grass = peak(c?.grassPollen, h?.grassPollen),
        mugwort = peak(c?.mugwortPollen, h?.mugwortPollen),
        olive = peak(c?.olivePollen, h?.olivePollen),
        ragweed = peak(c?.ragweedPollen, h?.ragweedPollen),
    ).takeIf { p -> listOf(p.alder, p.birch, p.grass, p.mugwort, p.olive, p.ragweed).any { it != null } }

    val aq = AirQuality(
        europeanAqi = c?.europeanAqi?.roundToInt(),
        pm25 = c?.pm25,
        pm10 = c?.pm10,
        ozone = c?.ozone,
        nitrogenDioxide = c?.nitrogenDioxide,
        pollen = pollen,
    )
    val empty = aq.europeanAqi == null && aq.pm25 == null && aq.pm10 == null && aq.pollen == null
    return if (empty) null else aq
}

fun GeoResultDto.toPlace(): Place = Place(
    name = name,
    region = admin1,
    country = country,
    countryCode = countryCode,
    latitude = latitude,
    longitude = longitude,
)
