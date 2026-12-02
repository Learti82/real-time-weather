package com.realtimeweather.app.ui.cities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.data.repository.CityRepository
import com.realtimeweather.app.data.repository.WeatherRefresher
import com.realtimeweather.app.data.repository.WeatherRepository
import com.realtimeweather.app.data.settings.SettingsRepository
import com.realtimeweather.app.domain.CachedWeather
import com.realtimeweather.app.domain.City
import com.realtimeweather.app.domain.Place
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data object Error : SearchState
    data class Results(val places: List<Place>) : SearchState
}

data class CityRow(val city: City, val weather: CachedWeather?)

data class CitiesUiState(
    val rows: List<CityRow> = emptyList(),
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val hasCurrentLocation: Boolean = false,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class CitiesViewModel @Inject constructor(
    private val cityRepository: CityRepository,
    private val refresher: WeatherRefresher,
    weatherRepository: WeatherRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _search = MutableStateFlow<SearchState>(SearchState.Idle)
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val _locating = MutableStateFlow(false)
    val locating: StateFlow<Boolean> = _locating.asStateFlow()

    val uiState: StateFlow<CitiesUiState> = combine(
        cityRepository.observeCities(),
        weatherRepository.observeAll(),
        settingsRepository.settings,
    ) { cities, weather, settings ->
        CitiesUiState(
            rows = cities.map { CityRow(it, weather[it.id]) },
            unit = settings.temperatureUnit,
            hasCurrentLocation = cities.any { it.isCurrentLocation },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CitiesUiState())

    init {
        viewModelScope.launch {
            _query.debounce(350).distinctUntilChanged().collectLatest { q ->
                if (q.trim().length < 2) {
                    _search.value = SearchState.Idle
                } else {
                    _search.value = SearchState.Loading
                    _search.value = cityRepository.search(q).fold(
                        onSuccess = { SearchState.Results(it) },
                        onFailure = { SearchState.Error },
                    )
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun add(place: Place, onAdded: (Long) -> Unit) {
        viewModelScope.launch {
            val id = cityRepository.addCity(place)
            _query.value = ""
            onAdded(id)
            cityRepository.cities().firstOrNull { it.id == id }?.let { refresher.refresh(it) }
        }
    }

    fun remove(cityId: Long) {
        viewModelScope.launch { cityRepository.remove(cityId) }
    }

    fun move(cityId: Long, up: Boolean) {
        viewModelScope.launch { cityRepository.move(cityId, up) }
    }

    /** Adds/updates the GPS city. [onResult] gets its id, or null if location is unavailable. */
    fun useMyLocation(onResult: (Long?) -> Unit) {
        viewModelScope.launch {
            _locating.value = true
            val id = cityRepository.useCurrentLocation()
            _locating.value = false
            onResult(id)
            if (id != null) cityRepository.cities().firstOrNull { it.id == id }?.let { refresher.refresh(it) }
        }
    }
}
