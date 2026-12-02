package com.realtimeweather.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.realtimeweather.app.BuildConfig
import com.realtimeweather.app.R
import com.realtimeweather.app.core.format.TemperatureUnit
import com.realtimeweather.app.data.settings.AppSettings
import com.realtimeweather.app.data.settings.SettingsRepository
import com.realtimeweather.app.ui.components.TextSecondary
import com.realtimeweather.app.ui.components.TextTertiary
import com.realtimeweather.app.xiaomi.XiaomiSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setUnit(unit: TemperatureUnit) = viewModelScope.launch { repository.setTemperatureUnit(unit) }

    fun setAlerts(enabled: Boolean) = viewModelScope.launch { repository.setSevereAlertsEnabled(enabled) }
}

private val ScreenBackground = Color(0xFF0E1830)

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onShowSetup: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setAlerts(granted)
    }

    Scaffold(
        containerColor = ScreenBackground,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Group(stringResource(R.string.temp_unit)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    TemperatureUnit.entries.forEachIndexed { index, unit ->
                        SegmentedButton(
                            selected = settings.temperatureUnit == unit,
                            onClick = { viewModel.setUnit(unit) },
                            shape = SegmentedButtonDefaults.itemShape(index, TemperatureUnit.entries.size),
                        ) {
                            Text(stringResource(if (unit == TemperatureUnit.CELSIUS) R.string.celsius else R.string.fahrenheit))
                        }
                    }
                }
            }

            Group(stringResource(R.string.alerts_group)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.alerts_title), color = Color.White, fontSize = 16.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(stringResource(R.string.alerts_desc), color = TextTertiary, fontSize = 13.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.severeAlertsEnabled,
                        onCheckedChange = { enable ->
                            val needsPermission = enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setAlerts(enable)
                            }
                        },
                    )
                }
            }

            Group(stringResource(R.string.background_title)) {
                Text(stringResource(R.string.background_desc), color = TextTertiary, fontSize = 13.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(4.dp))
                LinkRow(stringResource(R.string.open_autostart)) { XiaomiSettings.openAutostart(context) }
                LinkRow(stringResource(R.string.open_battery)) { XiaomiSettings.openBatterySaver(context) }
                LinkRow(stringResource(R.string.show_setup_again), onClick = onShowSetup)
            }

            Group(stringResource(R.string.language_title)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    LinkRow(stringResource(R.string.language_desc)) {
                        if (!XiaomiSettings.openAppLanguageSettings(context)) XiaomiSettings.openAppDetails(context)
                    }
                } else {
                    Text(stringResource(R.string.language_follow_system), color = TextTertiary, fontSize = 13.sp)
                }
            }

            Group(stringResource(R.string.about_title)) {
                Text(stringResource(R.string.version_fmt, BuildConfig.VERSION_NAME), color = TextSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.data_attribution),
                    color = TextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { runCatching { uriHandler.openUri("https://open-meteo.com/") } },
                )
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.icons_credit), color = TextSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.privacy_note), color = TextTertiary, fontSize = 13.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(16.dp))
    Text(title, color = Color(0xFF9CC3FF), fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x14FFFFFF))
            .padding(16.dp),
        content = content,
    )
}

@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        @Suppress("DEPRECATION")
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = TextTertiary)
    }
}
