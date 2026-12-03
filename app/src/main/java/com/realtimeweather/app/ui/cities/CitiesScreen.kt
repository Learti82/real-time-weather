package com.realtimeweather.app.ui.cities

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.realtimeweather.app.R
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.core.format.TimeFormat
import com.realtimeweather.app.core.format.Units
import com.realtimeweather.app.core.weather.WeatherCondition
import com.realtimeweather.app.core.weather.WeatherVisuals
import com.realtimeweather.app.domain.Place
import com.realtimeweather.app.domain.Timeline
import com.realtimeweather.app.ui.components.TextSecondary
import com.realtimeweather.app.ui.components.TextTertiary
import com.realtimeweather.app.ui.components.WeatherIconImage
import com.realtimeweather.app.ui.main.displayName
import kotlinx.coroutines.launch

private val ScreenBackground = Color(0xFF0E1830)

@Composable
fun CitiesRoute(
    onBack: () -> Unit,
    onCitySelected: (Long) -> Unit,
    viewModel: CitiesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val locating by viewModel.locating.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val onLocated: (Long?) -> Unit = { id ->
        if (id == null) scope.launch { snackbar.showSnackbar(context.getString(R.string.location_unavailable)) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) viewModel.useMyLocation(onLocated) else onLocated(null)
    }

    Scaffold(
        containerColor = ScreenBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cities_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ScreenBackground),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.cd_clear))
                        }
                    }
                },
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color(0x14FFFFFF),
                    focusedContainerColor = Color(0x1FFFFFFF),
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            if (query.isBlank()) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom + 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!state.hasCurrentLocation) {
                        item(key = "locate") {
                            UseMyLocation(locating) {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                                )
                            }
                        }
                    }
                    val manualIds = state.rows.filterNot { it.city.isCurrentLocation }.map { it.city.id }
                    items(state.rows, key = { it.city.id }) { row ->
                        val manualIndex = manualIds.indexOf(row.city.id)
                        CityCard(
                            row = row,
                            unit = state.unit,
                            canMoveUp = manualIndex > 0,
                            canMoveDown = manualIndex in 0 until manualIds.lastIndex,
                            canRemove = state.rows.size > 1,
                            onClick = { onCitySelected(row.city.id) },
                            onMoveUp = { viewModel.move(row.city.id, up = true) },
                            onMoveDown = { viewModel.move(row.city.id, up = false) },
                            onRemove = { viewModel.remove(row.city.id) },
                        )
                    }
                }
            } else {
                SearchResults(search, bottom) { place -> viewModel.add(place, onCitySelected) }
            }
        }
    }
}

@Composable
private fun UseMyLocation(locating: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x1FFFFFFF))
            .clickable(enabled = !locating, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_pin), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.use_my_location), color = Color.White, modifier = Modifier.weight(1f))
        if (locating) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
    }
}

@Composable
private fun CityCard(
    row: CityRow,
    unit: TemperatureUnit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val bundle = row.weather?.bundle
    val current = bundle?.current
    val condition = WeatherCondition.fromCode(current?.weatherCode)
    val visuals = current?.let { condition.visualsFor(it.isDay) } ?: WeatherVisuals.placeholder
    val today = bundle?.let {
        Timeline.today(it, TimeFormat.nowAt(it.timezone, it.utcOffsetSeconds).toLocalDate())
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(visuals.gradient.map { Color(it) }))
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row.city.isCurrentLocation) {
                        Icon(painterResource(R.drawable.ic_pin), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        row.city.displayName(),
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val subtitle = listOfNotNull(row.city.region, row.city.country).distinct().joinToString(", ")
                if (subtitle.isNotEmpty()) Text(subtitle, color = TextSecondary, fontSize = 13.sp, maxLines = 1)
            }
            if (current != null) {
                WeatherIconImage(condition.iconFor(current.isDay), 36.dp)
                Spacer(Modifier.width(8.dp))
                Text(Units.temperature(current.temperature, unit), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.width(8.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (current != null) {
                    stringResource(condition.labelFor(current.isDay)) +
                        (today?.let { "  ${Units.temperature(it.temperatureMin, unit)} / ${Units.temperature(it.temperatureMax, unit)}" } ?: "")
                } else {
                    ""
                },
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            if (!row.city.isCurrentLocation) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.move_up), tint = if (canMoveUp) Color.White else TextTertiary.copy(alpha = 0.3f))
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.move_down), tint = if (canMoveDown) Color.White else TextTertiary.copy(alpha = 0.3f))
                }
            }
            if (canRemove) {
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, stringResource(R.string.remove), tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SearchResults(search: SearchState, bottom: androidx.compose.ui.unit.Dp, onPick: (Place) -> Unit) {
    when (search) {
        SearchState.Idle -> Unit
        SearchState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White)
        }
        SearchState.Error -> Text(
            stringResource(R.string.search_error),
            color = TextSecondary,
            modifier = Modifier.padding(24.dp),
        )
        is SearchState.Results -> if (search.places.isEmpty()) {
            Text(stringResource(R.string.no_results), color = TextSecondary, modifier = Modifier.padding(24.dp))
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = bottom + 16.dp)) {
                items(search.places, key = { "${it.latitude},${it.longitude},${it.name}" }) { place ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(place) }
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                    ) {
                        Text(place.name, color = Color.White, fontSize = 17.sp)
                        val detail = listOfNotNull(place.region, place.country).distinct().joinToString(", ")
                        if (detail.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(detail, color = TextTertiary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
