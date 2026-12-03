package com.realtimeweather.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.core.suspendRunCatching
import com.realtimeweather.app.data.repository.CityRepository
import com.realtimeweather.app.data.repository.WeatherRefresher
import com.realtimeweather.app.data.repository.WeatherRepository
import com.realtimeweather.app.data.settings.SettingsRepository
import com.realtimeweather.app.domain.CachedWeather
import com.realtimeweather.app.domain.City
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainUiState(
    val loaded: Boolean = false,
    val cities: List<City> = emptyList(),
    val weather: Map<Long, CachedWeather> = emptyMap(),
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val refreshing: Set<Long> = emptySet(),
    /** Cities whose last refresh failed (offline / server error): we show cached data with a note. */
    val failed: Set<Long> = emptySet(),
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val cityRepository: CityRepository,
    private val weatherRepository: WeatherRepository,
    private val refresher: WeatherRefresher,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val refreshing = MutableStateFlow<Set<Long>>(emptySet())
    private val failed = MutableStateFlow<Set<Long>>(emptySet())
    private val bootstrapped = MutableStateFlow(false)

    val uiState: StateFlow<MainUiState> = combine(
        cityRepository.observeCities(),
        weatherRepository.observeAll(),
        settingsRepository.settings,
        combine(refreshing, failed, bootstrapped) { r, f, b -> Triple(r, f, b) },
    ) { cities, weather, settings, (r, f, booted) ->
        MainUiState(
            loaded = booted || cities.isNotEmpty(),
            cities = cities,
            weather = weather,
            unit = settings.temperatureUnit,
            refreshing = r,
            failed = f,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    init {
        viewModelScope.launch {
            suspendRunCatching { cityRepository.bootstrapIfEmpty() }
            bootstrapped.value = true
        }
    }

    /** Called when the app comes to the foreground and every 15 min while visible. */
    fun onForegroundTick(visibleCityId: Long?) {
        // 1) Fetch fresh "current" data right away for the city on screen.
        val target = visibleCityId ?: uiState.value.cities.firstOrNull()?.id
        target?.let { refresh(it) }
        // 2) In parallel, keep the GPS city in sync with where the phone is now.
        viewModelScope.launch {
            val before = cityRepository.cities().firstOrNull { it.isCurrentLocation }
            val id = suspendRunCatching { cityRepository.updateCurrentLocation() }.getOrNull() ?: return@launch
            val after = cityRepository.cities().firstOrNull { it.id == id } ?: return@launch
            val moved = before == null || before.latitude != after.latitude || before.longitude != after.longitude
            if (moved) {
                jobs[id]?.join() // a refresh with the old coordinates may still be running
                refresh(id)
            }
        }
    }

    /** When the user swipes to a city: refresh only if its data is older than [maxAgeMs]. */
    fun refreshIfStale(cityId: Long, maxAgeMs: Long = 10 * 60_000L) {
        val cached = uiState.value.weather[cityId]
        if (cached == null || System.currentTimeMillis() - cached.fetchedAt > maxAgeMs) refresh(cityId)
    }

    private val jobs = mutableMapOf<Long, Job>()

    fun refresh(cityId: Long) {
        // Main-thread check-and-mark, so two quick calls can't start two fetches for one city.
        if (cityId in refreshing.value) return
        refreshing.update { it + cityId }
        jobs[cityId] = viewModelScope.launch {
            try {
                val city = cityRepository.cities().firstOrNull { it.id == cityId } ?: return@launch
                val result = refresher.refresh(city)
                failed.update { if (result.isSuccess) it - cityId else it + cityId }
            } finally {
                refreshing.update { it - cityId }
            }
        }
    }
}
