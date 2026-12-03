package com.realtimeweather.app.core.weather

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.realtimeweather.app.R

/**
 * The ONE place that maps Open-Meteo WMO weather codes to everything the UI needs:
 * condition label, day/night icon, background scene (gradient + particles) and severity.
 *
 * WMO codes used by Open-Meteo (https://open-meteo.com/en/docs, "WMO Weather interpretation codes"):
 *  0 clear · 1,2,3 mainly clear / partly cloudy / overcast · 45,48 fog · 51,53,55 drizzle ·
 *  56,57 freezing drizzle · 61,63,65 rain · 66,67 freezing rain · 71,73,75 snow · 77 snow grains ·
 *  80,81,82 rain showers · 85,86 snow showers · 95 thunderstorm · 96,99 thunderstorm with hail
 */
enum class WeatherCondition(
    val code: Int,
    @StringRes val label: Int,
    @StringRes val nightLabel: Int,
    val dayIcon: WeatherIcon,
    val nightIcon: WeatherIcon,
    val scene: WeatherScene,
    /** 0..1 – how strong the particle effect should be. */
    val intensity: Float,
    /** Heavy precipitation, freezing rain or thunder: used for severe-weather notifications. */
    val isSevere: Boolean = false,
) {
    CLEAR(0, R.string.condition_sunny, R.string.condition_clear, WeatherIcon.CLEAR_DAY, WeatherIcon.CLEAR_NIGHT, WeatherScene.CLEAR, 0f),
    MAINLY_CLEAR(1, R.string.condition_mostly_sunny, R.string.condition_mostly_clear, WeatherIcon.PARTLY_CLOUDY_DAY, WeatherIcon.PARTLY_CLOUDY_NIGHT, WeatherScene.CLEAR, 0.2f),
    PARTLY_CLOUDY(2, R.string.condition_partly_cloudy, R.string.condition_partly_cloudy, WeatherIcon.PARTLY_CLOUDY_DAY, WeatherIcon.PARTLY_CLOUDY_NIGHT, WeatherScene.PARTLY_CLOUDY, 0.5f),
    OVERCAST(3, R.string.condition_overcast, R.string.condition_overcast, WeatherIcon.CLOUDY, WeatherIcon.CLOUDY, WeatherScene.CLOUDY, 0.9f),
    FOG(45, R.string.condition_fog, R.string.condition_fog, WeatherIcon.FOG, WeatherIcon.FOG, WeatherScene.FOG, 0.7f),
    RIME_FOG(48, R.string.condition_rime_fog, R.string.condition_rime_fog, WeatherIcon.FOG, WeatherIcon.FOG, WeatherScene.FOG, 0.9f),
    DRIZZLE_LIGHT(51, R.string.condition_drizzle_light, R.string.condition_drizzle_light, WeatherIcon.DRIZZLE, WeatherIcon.DRIZZLE, WeatherScene.DRIZZLE, 0.3f),
    DRIZZLE(53, R.string.condition_drizzle, R.string.condition_drizzle, WeatherIcon.DRIZZLE, WeatherIcon.DRIZZLE, WeatherScene.DRIZZLE, 0.5f),
    DRIZZLE_DENSE(55, R.string.condition_drizzle_dense, R.string.condition_drizzle_dense, WeatherIcon.DRIZZLE, WeatherIcon.DRIZZLE, WeatherScene.DRIZZLE, 0.7f),
    FREEZING_DRIZZLE_LIGHT(56, R.string.condition_freezing_drizzle_light, R.string.condition_freezing_drizzle_light, WeatherIcon.FREEZING_RAIN, WeatherIcon.FREEZING_RAIN, WeatherScene.FREEZING_RAIN, 0.4f),
    FREEZING_DRIZZLE_DENSE(57, R.string.condition_freezing_drizzle_dense, R.string.condition_freezing_drizzle_dense, WeatherIcon.FREEZING_RAIN, WeatherIcon.FREEZING_RAIN, WeatherScene.FREEZING_RAIN, 0.6f),
    RAIN_LIGHT(61, R.string.condition_rain_light, R.string.condition_rain_light, WeatherIcon.RAIN, WeatherIcon.RAIN, WeatherScene.RAIN, 0.4f),
    RAIN(63, R.string.condition_rain, R.string.condition_rain, WeatherIcon.RAIN, WeatherIcon.RAIN, WeatherScene.RAIN, 0.7f),
    RAIN_HEAVY(65, R.string.condition_rain_heavy, R.string.condition_rain_heavy, WeatherIcon.HEAVY_RAIN, WeatherIcon.HEAVY_RAIN, WeatherScene.RAIN, 1f, isSevere = true),
    FREEZING_RAIN_LIGHT(66, R.string.condition_freezing_rain_light, R.string.condition_freezing_rain_light, WeatherIcon.FREEZING_RAIN, WeatherIcon.FREEZING_RAIN, WeatherScene.FREEZING_RAIN, 0.6f),
    FREEZING_RAIN_HEAVY(67, R.string.condition_freezing_rain_heavy, R.string.condition_freezing_rain_heavy, WeatherIcon.FREEZING_RAIN, WeatherIcon.FREEZING_RAIN, WeatherScene.FREEZING_RAIN, 1f, isSevere = true),
    SNOW_LIGHT(71, R.string.condition_snow_light, R.string.condition_snow_light, WeatherIcon.SNOW, WeatherIcon.SNOW, WeatherScene.SNOW, 0.4f),
    SNOW(73, R.string.condition_snow, R.string.condition_snow, WeatherIcon.SNOW, WeatherIcon.SNOW, WeatherScene.SNOW, 0.7f),
    SNOW_HEAVY(75, R.string.condition_snow_heavy, R.string.condition_snow_heavy, WeatherIcon.HEAVY_SNOW, WeatherIcon.HEAVY_SNOW, WeatherScene.SNOW, 1f, isSevere = true),
    SNOW_GRAINS(77, R.string.condition_snow_grains, R.string.condition_snow_grains, WeatherIcon.SNOW, WeatherIcon.SNOW, WeatherScene.SNOW, 0.4f),
    SHOWERS_LIGHT(80, R.string.condition_showers_light, R.string.condition_showers_light, WeatherIcon.SHOWERS_DAY, WeatherIcon.SHOWERS_NIGHT, WeatherScene.RAIN, 0.4f),
    SHOWERS(81, R.string.condition_showers, R.string.condition_showers, WeatherIcon.SHOWERS_DAY, WeatherIcon.SHOWERS_NIGHT, WeatherScene.RAIN, 0.7f),
    SHOWERS_VIOLENT(82, R.string.condition_showers_violent, R.string.condition_showers_violent, WeatherIcon.HEAVY_RAIN, WeatherIcon.HEAVY_RAIN, WeatherScene.RAIN, 1f, isSevere = true),
    SNOW_SHOWERS_LIGHT(85, R.string.condition_snow_showers_light, R.string.condition_snow_showers_light, WeatherIcon.SNOW, WeatherIcon.SNOW, WeatherScene.SNOW, 0.5f),
    SNOW_SHOWERS_HEAVY(86, R.string.condition_snow_showers_heavy, R.string.condition_snow_showers_heavy, WeatherIcon.HEAVY_SNOW, WeatherIcon.HEAVY_SNOW, WeatherScene.SNOW, 1f, isSevere = true),
    THUNDERSTORM(95, R.string.condition_thunderstorm, R.string.condition_thunderstorm, WeatherIcon.THUNDERSTORM, WeatherIcon.THUNDERSTORM, WeatherScene.THUNDERSTORM, 0.8f, isSevere = true),
    THUNDERSTORM_HAIL_LIGHT(96, R.string.condition_thunderstorm_hail, R.string.condition_thunderstorm_hail, WeatherIcon.HAIL, WeatherIcon.HAIL, WeatherScene.THUNDERSTORM, 0.9f, isSevere = true),
    THUNDERSTORM_HAIL_HEAVY(99, R.string.condition_thunderstorm_hail_heavy, R.string.condition_thunderstorm_hail_heavy, WeatherIcon.HAIL, WeatherIcon.HAIL, WeatherScene.THUNDERSTORM, 1f, isSevere = true),
    UNKNOWN(-1, R.string.condition_unknown, R.string.condition_unknown, WeatherIcon.CLOUDY, WeatherIcon.CLOUDY, WeatherScene.CLOUDY, 0.5f);

    @StringRes
    fun labelFor(isDay: Boolean): Int = if (isDay) label else nightLabel

    fun iconFor(isDay: Boolean): WeatherIcon = if (isDay) dayIcon else nightIcon

    fun visualsFor(isDay: Boolean): SceneVisuals = WeatherVisuals.forScene(scene, isDay, this)

    companion object {
        private val byCode = entries.filter { it.code >= 0 }.associateBy { it.code }

        /** Maps any WMO code to a condition. Unknown or missing codes map to [UNKNOWN]. */
        fun fromCode(code: Int?): WeatherCondition = code?.let { byCode[it] } ?: UNKNOWN
    }
}

/** Visual family of a condition: decides the background gradient and particle effect. */
enum class WeatherScene { CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, FREEZING_RAIN, SNOW, THUNDERSTORM }

/** Particle animation drawn on top of the gradient. */
enum class ParticleEffect { SUN_GLOW, STARS, CLOUDS, FOG, DRIZZLE, RAIN, SLEET, SNOW, THUNDER }

/** Original weather icons (hand-written vector drawables in res/drawable, MIT licensed). */
enum class WeatherIcon(@DrawableRes val resId: Int) {
    CLEAR_DAY(R.drawable.ic_wx_clear_day),
    CLEAR_NIGHT(R.drawable.ic_wx_clear_night),
    PARTLY_CLOUDY_DAY(R.drawable.ic_wx_partly_cloudy_day),
    PARTLY_CLOUDY_NIGHT(R.drawable.ic_wx_partly_cloudy_night),
    CLOUDY(R.drawable.ic_wx_cloudy),
    FOG(R.drawable.ic_wx_fog),
    DRIZZLE(R.drawable.ic_wx_drizzle),
    RAIN(R.drawable.ic_wx_rain),
    HEAVY_RAIN(R.drawable.ic_wx_heavy_rain),
    SHOWERS_DAY(R.drawable.ic_wx_showers_day),
    SHOWERS_NIGHT(R.drawable.ic_wx_showers_night),
    FREEZING_RAIN(R.drawable.ic_wx_freezing_rain),
    SNOW(R.drawable.ic_wx_snow),
    HEAVY_SNOW(R.drawable.ic_wx_heavy_snow),
    THUNDERSTORM(R.drawable.ic_wx_thunderstorm),
    HAIL(R.drawable.ic_wx_hail),
    SUNRISE(R.drawable.ic_wx_sunrise),
    SUNSET(R.drawable.ic_wx_sunset),
}

/**
 * Background description for a scene. Colors are ARGB longs (top → bottom) so this stays
 * testable without Compose; the UI wraps them in Compose `Color`s.
 */
data class SceneVisuals(
    val scene: WeatherScene,
    val isDay: Boolean,
    val gradient: List<Long>,
    val particles: ParticleEffect,
    val intensity: Float,
    /** True for light backgrounds (snow, fog by day): cards get a darker tint for contrast. */
    val isPale: Boolean,
    @DrawableRes val widgetBackground: Int,
)

object WeatherVisuals {

    fun forScene(scene: WeatherScene, isDay: Boolean, condition: WeatherCondition? = null): SceneVisuals {
        val intensity = condition?.intensity ?: 0.6f
        return when (scene) {
            WeatherScene.CLEAR -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF3A66D4, 0xFF6577DE, 0xFF9A88E6), ParticleEffect.SUN_GLOW, intensity, false, R.drawable.widget_bg_clear_day)
            } else {
                SceneVisuals(scene, false, listOf(0xFF081230, 0xFF12204A, 0xFF1F2E60), ParticleEffect.STARS, intensity, false, R.drawable.widget_bg_clear_night)
            }
            WeatherScene.PARTLY_CLOUDY -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF4471C6, 0xFF6C82D2, 0xFF9497D8), ParticleEffect.CLOUDS, intensity, false, R.drawable.widget_bg_clear_day)
            } else {
                SceneVisuals(scene, false, listOf(0xFF0F1A3B, 0xFF1B2950, 0xFF2A3862), ParticleEffect.CLOUDS, intensity, false, R.drawable.widget_bg_clear_night)
            }
            WeatherScene.CLOUDY -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF587296, 0xFF7489A9, 0xFF92A3BB), ParticleEffect.CLOUDS, intensity, false, R.drawable.widget_bg_cloudy_day)
            } else {
                SceneVisuals(scene, false, listOf(0xFF181F30, 0xFF232C41, 0xFF303A50), ParticleEffect.CLOUDS, intensity, false, R.drawable.widget_bg_cloudy_night)
            }
            WeatherScene.FOG -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF74849A, 0xFF8E9BAD, 0xFFA8B2BF), ParticleEffect.FOG, intensity, true, R.drawable.widget_bg_fog)
            } else {
                SceneVisuals(scene, false, listOf(0xFF262D38, 0xFF363E4A, 0xFF464E5A), ParticleEffect.FOG, intensity, false, R.drawable.widget_bg_cloudy_night)
            }
            WeatherScene.DRIZZLE -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF4C5E74, 0xFF64778C, 0xFF7E90A3), ParticleEffect.DRIZZLE, intensity, false, R.drawable.widget_bg_rain)
            } else {
                SceneVisuals(scene, false, listOf(0xFF19222E, 0xFF243040, 0xFF313E50), ParticleEffect.DRIZZLE, intensity, false, R.drawable.widget_bg_rain_night)
            }
            WeatherScene.RAIN -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF43546A, 0xFF5B6D83, 0xFF76889C), ParticleEffect.RAIN, intensity, false, R.drawable.widget_bg_rain)
            } else {
                SceneVisuals(scene, false, listOf(0xFF151D28, 0xFF202B3A, 0xFF2D3A4C), ParticleEffect.RAIN, intensity, false, R.drawable.widget_bg_rain_night)
            }
            WeatherScene.FREEZING_RAIN -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF4F6379, 0xFF6C8098, 0xFF8B9EB3), ParticleEffect.SLEET, intensity, false, R.drawable.widget_bg_rain)
            } else {
                SceneVisuals(scene, false, listOf(0xFF18212D, 0xFF25303F, 0xFF344152), ParticleEffect.SLEET, intensity, false, R.drawable.widget_bg_rain_night)
            }
            WeatherScene.SNOW -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF7C94B1, 0xFF9CB0C7, 0xFFBDCBDA), ParticleEffect.SNOW, intensity, true, R.drawable.widget_bg_snow)
            } else {
                SceneVisuals(scene, false, listOf(0xFF27344B, 0xFF3A485F, 0xFF526077), ParticleEffect.SNOW, intensity, false, R.drawable.widget_bg_snow_night)
            }
            WeatherScene.THUNDERSTORM -> if (isDay) {
                SceneVisuals(scene, true, listOf(0xFF2D334E, 0xFF424468, 0xFF585477), ParticleEffect.THUNDER, intensity, false, R.drawable.widget_bg_storm)
            } else {
                SceneVisuals(scene, false, listOf(0xFF14162A, 0xFF212338, 0xFF2F2F48), ParticleEffect.THUNDER, intensity, false, R.drawable.widget_bg_storm)
            }
        }
    }

    /** Neutral backdrop used while nothing is loaded yet. */
    val placeholder: SceneVisuals = forScene(WeatherScene.CLEAR, isDay = false)
}
