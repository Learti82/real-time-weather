package com.realtimeweather.app.ui.main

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.realtimeweather.app.R
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.core.format.TimeFormat
import com.realtimeweather.app.core.format.Units
import com.realtimeweather.app.core.weather.AqiLevel
import com.realtimeweather.app.core.weather.WeatherCondition
import com.realtimeweather.app.core.weather.WeatherVisuals
import com.realtimeweather.app.domain.CachedWeather
import com.realtimeweather.app.domain.City
import com.realtimeweather.app.domain.DailyPoint
import com.realtimeweather.app.domain.PollenSummarizer
import com.realtimeweather.app.domain.Timeline
import com.realtimeweather.app.ui.background.WeatherBackground
import com.realtimeweather.app.ui.components.LocalPaleBackground
import com.realtimeweather.app.ui.components.PageDots
import com.realtimeweather.app.ui.components.TextSecondary
import com.realtimeweather.app.ui.components.TextTertiary
import com.realtimeweather.app.ui.components.rememberTicker
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.minutes

@Composable
fun MainRoute(
    selectCityId: Long?,
    onSelectionConsumed: () -> Unit,
    onOpenCities: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MainScreen(
        state = state,
        selectCityId = selectCityId,
        onSelectionConsumed = onSelectionConsumed,
        onOpenCities = onOpenCities,
        onOpenSettings = onOpenSettings,
        onRefresh = viewModel::refresh,
        onPageShown = { viewModel.refreshIfStale(it) },
        onForegroundTick = viewModel::onForegroundTick,
    )
}

@Composable
fun MainScreen(
    state: MainUiState,
    selectCityId: Long? = null,
    onSelectionConsumed: () -> Unit = {},
    onOpenCities: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onRefresh: (Long) -> Unit = {},
    onPageShown: (Long) -> Unit = {},
    onForegroundTick: (Long?) -> Unit = {},
    animateBackground: Boolean = true,
    nowMillis: Long? = null,
) {
    val cities = state.cities
    val pagerState = rememberPagerState(pageCount = { cities.size })
    val currentCity = cities.getOrNull(pagerState.currentPage)
    val current = currentCity?.let { state.weather[it.id] }?.bundle?.current
    val visuals = current?.let { WeatherCondition.fromCode(it.weatherCode).visualsFor(it.isDay) } ?: WeatherVisuals.placeholder

    // A city tapped in the Cities screen.
    LaunchedEffect(selectCityId, cities) {
        if (selectCityId != null) {
            val index = cities.indexOfFirst { it.id == selectCityId }
            if (index >= 0) {
                pagerState.scrollToPage(index)
                onSelectionConsumed()
            }
        }
    }

    // Swiping to a city refreshes it when its data is stale.
    val settledCityId = cities.getOrNull(pagerState.settledPage)?.id
    LaunchedEffect(settledCityId) { settledCityId?.let(onPageShown) }

    // Every time the app becomes visible: fetch now, then every 15 minutes while visible.
    val latestCityId by rememberUpdatedState(settledCityId)
    val latestTick by rememberUpdatedState(onForegroundTick)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                latestTick(latestCityId)
                delay(15.minutes)
            }
        }
    }

    CompositionLocalProvider(LocalPaleBackground provides visuals.isPale) {
        Box(Modifier.fillMaxSize()) {
            WeatherBackground(visuals, animate = animateBackground)
            Column(Modifier.fillMaxSize()) {
                TopBar(
                    city = currentCity,
                    pageCount = cities.size,
                    currentPage = pagerState.currentPage,
                    onOpenCities = onOpenCities,
                    onOpenSettings = onOpenSettings,
                )
                if (cities.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        key = { page -> cities.getOrNull(page)?.id ?: page },
                        beyondViewportPageCount = 1,
                    ) { page ->
                        val city = cities[page]
                        CityPage(
                            cached = state.weather[city.id],
                            unit = state.unit,
                            refreshing = city.id in state.refreshing,
                            failed = city.id in state.failed,
                            onRefresh = { onRefresh(city.id) },
                            nowMillis = nowMillis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun City.displayName(): String = name.ifBlank { stringResource(R.string.my_location) }

@Composable
private fun TopBar(
    city: City?,
    pageCount: Int,
    currentPage: Int,
    onOpenCities: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 6.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (city?.isCurrentLocation == true) {
                    Icon(
                        painterResource(R.drawable.ic_pin),
                        contentDescription = stringResource(R.string.cd_current_location),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = city?.displayName().orEmpty(),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.height(5.dp)) { PageDots(pageCount, currentPage) }
        }
        IconButton(onClick = onOpenCities) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_manage_cities), tint = Color.White)
        }
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.cd_settings), tint = Color.White)
        }
    }
}

@Composable
private fun CityPage(
    cached: CachedWeather?,
    unit: TemperatureUnit,
    refreshing: Boolean,
    failed: Boolean,
    onRefresh: () -> Unit,
    nowMillis: Long?,
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = Color(0xFF2A3A5E),
                color = Color.White,
            )
        },
    ) {
        if (cached == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.padding(top = 160.dp, start = 32.dp, end = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (failed) {
                        Text(stringResource(R.string.error_no_data), color = Color.White, textAlign = TextAlign.Center)
                    } else {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.loading), color = TextSecondary)
                    }
                }
            }
        } else {
            WeatherContent(cached, unit, failed, nowMillis)
        }
    }
}

@Composable
private fun WeatherContent(cached: CachedWeather, unit: TemperatureUnit, failed: Boolean, nowMillis: Long?) {
    val bundle = cached.bundle
    val tick = nowMillis ?: rememberTicker()
    val localNow = remember(bundle, tick / 60_000) { TimeFormat.nowAt(bundle.timezone, bundle.utcOffsetSeconds, tick) }
    val today = localNow.toLocalDate()
    val hourly = remember(bundle, localNow.hour, localNow.minute) { Timeline.hourly(bundle, localNow) }
    val days = remember(bundle, today) { Timeline.daily(bundle, today) }
    val todayPoint = remember(bundle, today) { Timeline.today(bundle, today) }
    val pollen = remember(bundle) { PollenSummarizer.summarize(bundle.airQuality?.pollen) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") { CurrentHeader(cached, todayPoint, unit, failed, tick) }
        if (pollen != null) item(key = "pollen") { PollenPill(pollen) }
        item(key = "hourly") { HourlyCard(hourly, unit) }
        item(key = "daily") { DailyCard(days, today, unit) }
        item(key = "details") { DetailsGrid(bundle, todayPoint, localNow, unit) }
        bundle.airQuality?.takeIf { it.europeanAqi != null }?.let { aq -> item(key = "aqi") { AirQualityCard(aq) } }
        item(key = "footer") { Footer() }
    }
}

@Composable
private fun CurrentHeader(cached: CachedWeather, today: DailyPoint?, unit: TemperatureUnit, failed: Boolean, now: Long) {
    val current = cached.bundle.current
    val condition = WeatherCondition.fromCode(current.weatherCode)
    val aqi = cached.bundle.airQuality?.europeanAqi
    val conditionLine = buildString {
        append(stringResource(condition.labelFor(current.isDay)))
        if (today != null) {
            append("   ")
            append(Units.temperature(today.temperatureMin, unit)).append(" / ").append(Units.temperature(today.temperatureMax, unit))
        }
        if (aqi != null) {
            append("   ")
            append(stringResource(R.string.aqi_inline, aqi, stringResource(AqiLevel.from(aqi).label)))
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 28.dp, bottom = 84.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = Units.temperatureValue(current.temperature, unit),
                color = Color.White,
                fontSize = 112.sp,
                lineHeight = 112.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-4).sp,
            )
            Text(
                text = "°",
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.padding(top = 12.dp, start = 2.dp),
            )
        }
        Text(conditionLine, color = Color.White, fontSize = 17.sp, lineHeight = 24.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = updatedLabel(cached.fetchedAt, now) + if (failed) " · " + stringResource(R.string.offline_cached) else "",
            color = TextTertiary,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun updatedLabel(fetchedAt: Long, now: Long): String {
    val minutes = ((now - fetchedAt) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1 -> stringResource(R.string.updated_just_now)
        minutes < 60 -> stringResource(R.string.updated_min_ago, minutes.toInt())
        minutes < 48 * 60 -> stringResource(R.string.updated_hours_ago, (minutes / 60).toInt())
        else -> stringResource(R.string.updated_days_ago, (minutes / (24 * 60)).toInt())
    }
}

@Composable
private fun Footer() {
    val uriHandler = LocalUriHandler.current
    Text(
        text = stringResource(R.string.data_attribution),
        color = TextTertiary,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { runCatching { uriHandler.openUri("https://open-meteo.com/") } }
            .padding(vertical = 8.dp),
    )
}
