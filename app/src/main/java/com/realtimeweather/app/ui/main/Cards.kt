package com.realtimeweather.app.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.realtimeweather.app.R
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.core.format.TimeFormat
import com.realtimeweather.app.core.format.Units
import com.realtimeweather.app.core.weather.AqiLevel
import com.realtimeweather.app.core.weather.Compass
import com.realtimeweather.app.core.weather.PollenLevel
import com.realtimeweather.app.core.weather.UvLevel
import com.realtimeweather.app.core.weather.WeatherCondition
import com.realtimeweather.app.core.weather.WeatherIcon
import com.realtimeweather.app.domain.AirQuality
import com.realtimeweather.app.domain.DailyPoint
import com.realtimeweather.app.domain.HourlyEntry
import com.realtimeweather.app.domain.PollenSummary
import com.realtimeweather.app.domain.WeatherBundle
import com.realtimeweather.app.ui.components.GlassCard
import com.realtimeweather.app.ui.components.LocalPaleBackground
import com.realtimeweather.app.ui.components.TextSecondary
import com.realtimeweather.app.ui.components.TextTertiary
import com.realtimeweather.app.ui.components.WeatherIconImage
import com.realtimeweather.app.ui.components.cardTint
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.format.TextStyle as JavaTextStyle
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val RainBlue = Color(0xFF9FD4FF)

// ---------------------------------------------------------------- Pollen pill

@Composable
fun PollenPill(summary: PollenSummary) {
    val color = when (summary.level) {
        PollenLevel.VERY_LOW -> Color(0xFF8BE3A9)
        PollenLevel.LOW -> Color(0xFFCDE67E)
        PollenLevel.MODERATE -> Color(0xFFF6C453)
        PollenLevel.HIGH -> Color(0xFFFF8A65)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cardTint(LocalPaleBackground.current))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_leaf), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.pollen_inline, stringResource(summary.level.label)),
            color = Color.White,
            fontSize = 14.sp,
        )
        if (summary.level != PollenLevel.VERY_LOW) {
            Text(" · " + stringResource(summary.dominant.label), color = TextSecondary, fontSize = 14.sp)
        }
    }
}

// ---------------------------------------------------------------- Hourly

private val HourCellWidth = 60.dp

@Composable
fun HourlyCard(entries: List<HourlyEntry>, unit: TemperatureUnit) {
    if (entries.isEmpty()) return
    val temps = remember(entries) {
        entries.map {
            when (it) {
                is HourlyEntry.Hour -> it.temperature
                is HourlyEntry.SunEvent -> it.temperature
            }
        }
    }
    // Keep at least a 6° span so tiny fluctuations don't look like big swings.
    val mid = (temps.min() + temps.max()) / 2
    val span = maxOf(temps.max() - temps.min(), 6.0)
    val minT = mid - span / 2
    val maxT = mid + span / 2
    GlassCard(title = stringResource(R.string.hourly_title), titleIcon = R.drawable.ic_clock, contentPadding = 14.dp) {
        LazyRow {
            itemsIndexed(entries, key = { _, e -> e.time.toString() + (e is HourlyEntry.SunEvent) }) { index, entry ->
                HourCell(
                    entry = entry,
                    temp = temps[index],
                    prev = temps.getOrNull(index - 1),
                    next = temps.getOrNull(index + 1),
                    minT = minT,
                    maxT = maxT,
                    unit = unit,
                )
            }
        }
    }
}

@Composable
private fun HourCell(
    entry: HourlyEntry,
    temp: Double,
    prev: Double?,
    next: Double?,
    minT: Double,
    maxT: Double,
    unit: TemperatureUnit,
) {
    val label = when (entry) {
        is HourlyEntry.Hour -> if (entry.isNow) stringResource(R.string.now) else entry.time.format(TimeFormat.HOUR_MINUTE)
        is HourlyEntry.SunEvent -> entry.time.format(TimeFormat.HOUR_MINUTE)
    }
    val icon = when (entry) {
        is HourlyEntry.Hour -> WeatherCondition.fromCode(entry.weatherCode).iconFor(entry.isDay)
        is HourlyEntry.SunEvent -> if (entry.isSunrise) WeatherIcon.SUNRISE else WeatherIcon.SUNSET
    }
    val curveLabel = when (entry) {
        is HourlyEntry.Hour -> Units.temperature(temp, unit)
        is HourlyEntry.SunEvent -> stringResource(if (entry.isSunrise) R.string.sunrise_short else R.string.sunset_short)
    }
    val precip = (entry as? HourlyEntry.Hour)?.precipitationProbability?.takeIf { it >= 20 }
    val highlight = entry is HourlyEntry.Hour && entry.isNow

    Column(Modifier.width(HourCellWidth), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            color = if (highlight) Color.White else TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
        )
        Spacer(Modifier.height(8.dp))
        WeatherIconImage(icon, 30.dp)
        Text(
            text = precip?.let { "$it%" } ?: "",
            color = RainBlue,
            fontSize = 11.sp,
            modifier = Modifier.height(16.dp),
        )
        TemperatureCurve(
            temp = temp,
            prev = prev,
            next = next,
            minT = minT,
            maxT = maxT,
            label = curveLabel,
            isEvent = entry is HourlyEntry.SunEvent,
        )
    }
}

@Composable
private fun TemperatureCurve(
    temp: Double,
    prev: Double?,
    next: Double?,
    minT: Double,
    maxT: Double,
    label: String,
    isEvent: Boolean,
) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(
        color = if (isEvent) Color(0xFFFFD98A) else Color.White,
        fontSize = if (isEvent) 11.sp else 14.sp,
        fontWeight = FontWeight.Medium,
    )
    Canvas(
        Modifier
            .width(HourCellWidth)
            .height(64.dp),
    ) {
        val top = 24.dp.toPx()
        val bottom = size.height - 8.dp.toPx()
        fun y(t: Double): Float {
            val range = (maxT - minT).takeIf { it > 0.01 } ?: 1.0
            val f = ((t - minT) / range).toFloat()
            return bottom - f * (bottom - top)
        }
        val cx = size.width / 2f
        val cy = y(temp)
        val lineColor = Color.White.copy(alpha = 0.55f)
        val stroke = 2.dp.toPx()
        if (prev != null) drawLine(lineColor, Offset(0f, y((prev + temp) / 2)), Offset(cx, cy), stroke, StrokeCap.Round)
        if (next != null) drawLine(lineColor, Offset(cx, cy), Offset(size.width, y((next + temp) / 2)), stroke, StrokeCap.Round)
        if (isEvent) {
            drawCircle(Color(0xFFFFD98A), radius = 3.dp.toPx(), center = Offset(cx, cy))
        } else {
            drawCircle(Color.White, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
        }
        val layout = measurer.measure(label, style)
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height - 5.dp.toPx()),
        )
    }
}

// ---------------------------------------------------------------- 15-day

@Composable
fun DailyCard(days: List<DailyPoint>, today: LocalDate, unit: TemperatureUnit) {
    if (days.isEmpty()) return
    val globalMin = days.minOf { it.temperatureMin }
    val globalMax = days.maxOf { it.temperatureMax }
    val locale = LocalConfiguration.current.locales[0]
    GlassCard(title = stringResource(R.string.daily_title), titleIcon = R.drawable.ic_calendar) {
        days.forEach { day ->
            val date = runCatching { LocalDate.parse(day.date) }.getOrNull() ?: return@forEach
            val name = when (ChronoUnit.DAYS.between(today, date)) {
                0L -> stringResource(R.string.today)
                1L -> stringResource(R.string.tomorrow)
                else -> date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, locale).replaceFirstChar { it.titlecase(locale) }
            }
            DailyRow(day, name, date.format(TimeFormat.DAY_MONTH), globalMin, globalMax, unit)
        }
    }
}

@Composable
private fun DailyRow(
    day: DailyPoint,
    name: String,
    date: String,
    globalMin: Double,
    globalMax: Double,
    unit: TemperatureUnit,
) {
    val condition = WeatherCondition.fromCode(day.weatherCode)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(78.dp)) {
            Text(name, color = Color.White, fontSize = 15.sp, maxLines = 1)
            Text(date, color = TextTertiary, fontSize = 12.sp)
        }
        WeatherIconImage(condition.dayIcon, 28.dp, contentDescription = stringResource(condition.label))
        val pop = day.precipitationProbabilityMax ?: 0
        Text(
            text = "$pop%",
            color = if (pop >= 30) RainBlue else TextTertiary,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
        Text(
            Units.temperature(day.temperatureMin, unit),
            color = TextSecondary,
            fontSize = 15.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
        TemperatureRangeBar(
            min = day.temperatureMin,
            max = day.temperatureMax,
            globalMin = globalMin,
            globalMax = globalMax,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .height(5.dp),
        )
        Text(
            Units.temperature(day.temperatureMax, unit),
            color = Color.White,
            fontSize = 15.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp),
        )
    }
}

private fun temperatureColor(celsius: Double): Color = when {
    celsius <= -5 -> Color(0xFF7FB2FF)
    celsius <= 5 -> Color(0xFF79D3F2)
    celsius <= 15 -> Color(0xFF8EE0B0)
    celsius <= 22 -> Color(0xFFF3D46B)
    celsius <= 30 -> Color(0xFFF7A35C)
    else -> Color(0xFFF06A5A)
}

@Composable
private fun TemperatureRangeBar(min: Double, max: Double, globalMin: Double, globalMax: Double, modifier: Modifier) {
    Canvas(modifier) {
        val range = (globalMax - globalMin).takeIf { it > 0.01 } ?: 1.0
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = r)
        val start = ((min - globalMin) / range * size.width).toFloat()
        val end = ((max - globalMin) / range * size.width).toFloat().coerceAtLeast(start + size.height)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(temperatureColor(min), temperatureColor(max)), startX = start, endX = end),
            topLeft = Offset(start, 0f),
            size = Size(end - start, size.height),
            cornerRadius = r,
        )
    }
}

// ---------------------------------------------------------------- Detail grid

@Composable
fun DetailsGrid(bundle: WeatherBundle, today: DailyPoint?, now: LocalDateTime, unit: TemperatureUnit) {
    val c = bundle.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val apparent = c.apparentTemperature
            DetailCard(
                title = stringResource(R.string.feels_like),
                icon = R.drawable.ic_thermometer,
                value = Units.temperature(apparent, unit),
                subtitle = when {
                    apparent == null -> ""
                    apparent < c.temperature - 1.5 -> stringResource(R.string.feels_colder)
                    apparent > c.temperature + 1.5 -> stringResource(R.string.feels_warmer)
                    else -> stringResource(R.string.feels_similar)
                },
                modifier = Modifier.weight(1f),
            )
            DetailCard(
                title = stringResource(R.string.humidity),
                icon = R.drawable.ic_drop,
                value = c.humidity?.let { "$it%" } ?: "--",
                subtitle = when (val h = c.humidity) {
                    null -> ""
                    in 0..29 -> stringResource(R.string.humidity_dry)
                    in 30..60 -> stringResource(R.string.humidity_comfortable)
                    else -> stringResource(R.string.humidity_humid)
                },
                modifier = Modifier.weight(1f),
            ) { c.humidity?.let { LevelBar(it / 100f, listOf(Color(0xFFB8E1FF), Color(0xFF4FA3F7))) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WindCard(bundle, Modifier.weight(1f))
            val uv = c.uvIndex ?: 0.0
            DetailCard(
                title = stringResource(R.string.uv_index),
                icon = R.drawable.ic_uv,
                value = uv.roundToInt().toString(),
                subtitle = stringResource(UvLevel.from(uv).label),
                modifier = Modifier.weight(1f),
            ) {
                LevelBar(
                    (uv / 11.0).toFloat(),
                    listOf(Color(0xFF6BD66B), Color(0xFFF5D547), Color(0xFFF59B42), Color(0xFFE8534A), Color(0xFF9C5BD6)),
                    marker = true,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val p = c.pressureMsl
            DetailCard(
                title = stringResource(R.string.pressure),
                icon = R.drawable.ic_gauge,
                value = Units.pressure(p),
                unitLabel = stringResource(R.string.unit_hpa),
                subtitle = when {
                    p == null -> ""
                    p >= 1020 -> stringResource(R.string.pressure_high)
                    p <= 1000 -> stringResource(R.string.pressure_low)
                    else -> stringResource(R.string.pressure_normal)
                },
                modifier = Modifier.weight(1f),
            )
            val (vis, isKm) = Units.visibility(c.visibility)
            val metres = c.visibility
            DetailCard(
                title = stringResource(R.string.visibility),
                icon = R.drawable.ic_eye,
                value = vis,
                unitLabel = stringResource(if (isKm) R.string.unit_km else R.string.unit_m),
                subtitle = when {
                    metres == null -> ""
                    metres >= 20_000 -> stringResource(R.string.visibility_excellent)
                    metres >= 10_000 -> stringResource(R.string.visibility_good)
                    metres >= 4_000 -> stringResource(R.string.visibility_moderate)
                    else -> stringResource(R.string.visibility_poor)
                },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SunCard(today, now, Modifier.weight(1f))
            DetailCard(
                title = stringResource(R.string.precipitation),
                icon = R.drawable.ic_umbrella,
                value = Units.millimetres(today?.precipitationSum ?: c.precipitation),
                unitLabel = stringResource(R.string.unit_mm),
                subtitle = stringResource(R.string.precip_chance, today?.precipitationProbabilityMax ?: 0),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(R.string.precip_now, Units.millimetres(c.precipitation)),
                    color = TextTertiary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun DetailCard(
    title: String,
    icon: Int,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    unitLabel: String? = null,
    extra: (@Composable () -> Unit)? = null,
) {
    GlassCard(modifier = modifier.height(142.dp), title = title, titleIcon = icon) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Normal)
            if (unitLabel != null) {
                Spacer(Modifier.width(4.dp))
                Text(unitLabel, color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        if (subtitle.isNotEmpty()) Text(subtitle, color = TextSecondary, fontSize = 13.sp, maxLines = 2, lineHeight = 16.sp)
        if (extra != null) {
            Spacer(Modifier.height(6.dp))
            extra()
        }
    }
}

@Composable
private fun LevelBar(fraction: Float, colors: List<Color>, marker: Boolean = false) {
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(6.dp),
    ) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        val f = fraction.coerceIn(0f, 1f)
        if (marker) {
            drawRoundRect(Brush.horizontalGradient(colors), cornerRadius = r)
            val x = (f * size.width).coerceIn(size.height / 2, size.width - size.height / 2)
            drawCircle(Color.White, radius = size.height * 0.9f, center = Offset(x, size.height / 2))
        } else {
            drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = r)
            drawRoundRect(
                Brush.horizontalGradient(colors),
                size = Size((f * size.width).coerceAtLeast(size.height), size.height),
                cornerRadius = r,
            )
        }
    }
}

@Composable
private fun WindCard(bundle: WeatherBundle, modifier: Modifier) {
    val c = bundle.current
    GlassCard(modifier = modifier.height(142.dp), title = stringResource(R.string.wind), titleIcon = R.drawable.ic_wind) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Units.windSpeed(c.windSpeed), color = Color.White, fontSize = 30.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.unit_kmh), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(bottom = 5.dp))
                }
                c.windDirection?.let { Text(stringResource(Compass.label(it)), color = TextSecondary, fontSize = 14.sp) }
            }
            c.windDirection?.let { dir ->
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    // Arrow shows where the wind blows TO (meteorological direction + 180°).
                    Icon(
                        painterResource(R.drawable.ic_wind_arrow),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate((dir + 180).toFloat()),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        c.windGusts?.let {
            Text(stringResource(R.string.wind_gusts, Units.windSpeed(it)), color = TextSecondary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SunCard(today: DailyPoint?, now: LocalDateTime, modifier: Modifier) {
    val sunrise = TimeFormat.parse(today?.sunrise)
    val sunset = TimeFormat.parse(today?.sunset)
    GlassCard(modifier = modifier.height(142.dp), title = stringResource(R.string.sunrise_sunset), titleIcon = R.drawable.ic_sunrise_small) {
        val progress = if (sunrise != null && sunset != null) {
            val total = ChronoUnit.MINUTES.between(sunrise, sunset).toFloat().coerceAtLeast(1f)
            (ChronoUnit.MINUTES.between(sunrise, now) / total).coerceIn(0f, 1f)
        } else {
            0f
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(40.dp),
        ) {
            val w = size.width
            val h = size.height
            val arcTop = 4.dp.toPx()
            drawArc(
                color = Color.White.copy(alpha = 0.35f),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(8.dp.toPx(), arcTop),
                size = Size(w - 16.dp.toPx(), (h - arcTop) * 2),
                style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))),
            )
            drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, h), Offset(w, h), 1.dp.toPx())
            val angle = Math.toRadians(180.0 + 180.0 * progress)
            val rx = (w - 16.dp.toPx()) / 2
            val ry = h - arcTop
            val sun = Offset((w / 2 + rx * cos(angle)).toFloat(), (h + ry * sin(angle)).toFloat())
            drawCircle(Color(0xFFFFD36B), radius = 5.dp.toPx(), center = sun)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(sunrise?.format(TimeFormat.HOUR_MINUTE) ?: "--:--", color = Color.White, fontSize = 18.sp)
                Text(stringResource(R.string.sunrise), color = TextTertiary, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(sunset?.format(TimeFormat.HOUR_MINUTE) ?: "--:--", color = Color.White, fontSize = 18.sp)
                Text(stringResource(R.string.sunset), color = TextTertiary, fontSize = 12.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- Air quality

@Composable
fun AirQualityCard(aq: AirQuality) {
    val aqi = aq.europeanAqi ?: return
    val level = AqiLevel.from(aqi)
    GlassCard(title = stringResource(R.string.air_quality), titleIcon = R.drawable.ic_air) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(aqi.toString(), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(level.label),
                color = Color(level.color),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 7.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.european_aqi), color = TextTertiary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        }
        Spacer(Modifier.height(10.dp))
        AqiScale(aqi)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", color = TextTertiary, fontSize = 11.sp)
            Text("100+", color = TextTertiary, fontSize = 11.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            Pollutant("PM2.5", aq.pm25)
            Pollutant("PM10", aq.pm10)
            Pollutant("O₃", aq.ozone)
            Pollutant("NO₂", aq.nitrogenDioxide)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.unit_ugm3),
            color = TextTertiary,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AqiScale(aqi: Int) {
    val levels = AqiLevel.entries
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val gap = 3.dp.toPx()
        val segment = (size.width - gap * (levels.size - 1)) / levels.size
        levels.forEachIndexed { i, level ->
            drawRoundRect(
                color = Color(level.color),
                topLeft = Offset(i * (segment + gap), 0f),
                size = Size(segment, size.height),
                cornerRadius = CornerRadius(size.height / 2, size.height / 2),
            )
        }
        // Scale: 0..120 maps to the full width (last band = 100+).
        val x = (aqi.coerceIn(0, 120) / 120f * size.width).coerceIn(size.height / 2, size.width - size.height / 2)
        drawCircle(Color.White, radius = size.height * 0.95f, center = Offset(x, size.height / 2))
        drawCircle(Color(level(aqi)), radius = size.height * 0.55f, center = Offset(x, size.height / 2))
    }
}

private fun level(aqi: Int): Long = AqiLevel.from(aqi).color

@Composable
private fun Pollutant(name: String, value: Double?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value?.let { if (it >= 100) it.roundToInt().toString() else Units.oneDecimal(it) } ?: "--", color = Color.White, fontSize = 18.sp)
        Text(name, color = TextTertiary, fontSize = 12.sp)
    }
}
