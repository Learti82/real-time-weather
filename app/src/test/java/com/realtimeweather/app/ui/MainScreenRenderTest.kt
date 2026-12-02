package com.realtimeweather.app.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.core.view.drawToBitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.realtimeweather.app.R
import com.realtimeweather.app.TestFixtures
import com.realtimeweather.app.core.weather.WeatherIcon
import com.realtimeweather.app.ui.components.WeatherIconImage
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.domain.CachedWeather
import com.realtimeweather.app.domain.City
import com.realtimeweather.app.domain.WeatherBundle
import com.realtimeweather.app.ui.main.MainScreen
import com.realtimeweather.app.ui.main.MainUiState
import com.realtimeweather.app.ui.theme.WeatherTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Renders the real main screen with recorded Open-Meteo data (no network) and checks the key
 * sections are present. PNGs are written to app/build/screenshots/ for visual review.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class MainScreenRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val city = City(1, "Peja", "Pec", "Kosovo", 42.66, 20.29, isCurrentLocation = true)

    /** 15:20 local time in Peja, 12 minutes after the data was fetched. */
    private val now = LocalDateTime.of(2026, 12, 2, 15, 20).atZone(ZoneId.of("Europe/Belgrade")).toInstant().toEpochMilli()

    private fun state(bundle: WeatherBundle, unit: TemperatureUnit = TemperatureUnit.CELSIUS) = MainUiState(
        loaded = true,
        cities = listOf(city, city.copy(id = 2, name = "Prishtina", isCurrentLocation = false)),
        weather = mapOf(
            1L to CachedWeather(1, bundle, now - 12 * 60_000),
            2L to CachedWeather(2, bundle, now - 12 * 60_000),
        ),
        unit = unit,
    )

    private fun render(name: String, bundle: WeatherBundle, unit: TemperatureUnit = TemperatureUnit.CELSIUS) {
        compose.setContent {
            WeatherTheme { MainScreen(state(bundle, unit), animateBackground = false, nowMillis = now) }
        }
        compose.waitForIdle()
        save(name)
    }

    private fun save(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        // Software-draw the whole window: Robolectric does not schedule real frame draws.
        val bitmap = compose.activity.window.decorView.drawToBitmap()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The pager also composes the neighbouring page, so a text may legitimately appear twice. */
    private fun assertShown(text: String, substring: Boolean = false) {
        val nodes = compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("\"$text\" is not on screen", nodes.isNotEmpty())
    }

    private fun day(code: Int): WeatherBundle {
        val b = TestFixtures.bundle()
        return b.copy(current = b.current.copy(weatherCode = code, isDay = true, temperature = if (code in 71..86) -2.0 else 14.0))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun clearNight_firstScreen() {
        render("main_clear_night", TestFixtures.bundle())
        assertShown("Peja")
        assertShown("Updated 12 min ago")
        assertShown("Clear", substring = true)
        assertShown("Air quality: 41 – Moderate", substring = true)
        assertShown("Pollen: Very low")
        assertShown("24-hour forecast")
    }

    @Test
    @Config(qualifiers = "w411dp-h3000dp-xxhdpi")
    fun clearNight_allCards() {
        render("main_all_cards", TestFixtures.bundle())
        listOf("15-day forecast", "Today", "Tomorrow", "Feels like", "Humidity", "Wind", "UV index", "Pressure",
            "Visibility", "Sunrise & sunset", "Precipitation", "Air quality", "PM2.5", "Sunset").forEach {
            assertShown(it)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sunnyDay() = render("main_sunny_day", day(0))

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun rainDay() = render("main_rain_day", day(63))

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun snowDay() = render("main_snow_day", day(73))

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun thunderstorm() = render("main_thunderstorm", day(95))

    @Test
    @Config(qualifiers = "w411dp-h600dp-xxhdpi")
    fun iconSheet() {
        compose.setContent {
            WeatherTheme {
                FlowRow(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF2A3F73))
                        .padding(12.dp),
                ) {
                    WeatherIcon.entries.forEach { icon ->
                        Column(Modifier.width(96.dp).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            WeatherIconImage(icon, 56.dp)
                            Text(icon.name.lowercase(), color = Color.White, fontSize = 9.sp)
                        }
                    }
                    Box(Modifier.padding(6.dp).size(84.dp).clip(CircleShape)) {
                        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
                        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
                    }
                }
            }
        }
        compose.waitForIdle()
        save("icons")
    }

    @Test
    @Config(qualifiers = "sq-w411dp-h3000dp-xxhdpi")
    fun albanianFahrenheit() {
        render("main_albanian_fahrenheit", TestFixtures.bundle(), TemperatureUnit.FAHRENHEIT)
        assertShown("Parashikimi 24-orësh")
        assertShown("Parashikimi 15-ditor")
        assertShown("Sot")
        assertShown("32") // -0.1 °C → 32 °F
    }
}
