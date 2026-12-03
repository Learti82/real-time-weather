package com.realtimeweather.app.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.realtimeweather.app.R
import com.realtimeweather.app.core.weather.WeatherVisuals
import com.realtimeweather.app.data.settings.SettingsRepository
import com.realtimeweather.app.ui.background.WeatherBackground
import com.realtimeweather.app.ui.components.TextSecondary
import com.realtimeweather.app.xiaomi.XiaomiSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {
    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            settings.setOnboardingDone(true)
            onDone()
        }
    }
}

private fun Context.granted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * One-time setup: location + notification permissions, and the two HyperOS switches that keep
 * background refresh alive (Autostart, Battery saver → "No restrictions").
 */
@Composable
fun OnboardingRoute(onDone: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val context = LocalContext.current
    var locationGranted by remember {
        mutableStateOf(context.granted(Manifest.permission.ACCESS_COARSE_LOCATION) || context.granted(Manifest.permission.ACCESS_FINE_LOCATION))
    }
    var notificationsGranted by remember {
        mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || context.granted(Manifest.permission.POST_NOTIFICATIONS))
    }
    var autostartOpened by rememberSaveable { mutableStateOf(false) }
    var batteryOpened by rememberSaveable { mutableStateOf(false) }
    var batteryExempt by remember { mutableStateOf(XiaomiSettings.isIgnoringBatteryOptimizations(context)) }

    LifecycleResumeEffect(Unit) {
        batteryExempt = XiaomiSettings.isIgnoringBatteryOptimizations(context)
        onPauseOrDispose { }
    }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        locationGranted = result.values.any { it }
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = granted
    }

    Box(Modifier.fillMaxSize()) {
        WeatherBackground(WeatherVisuals.placeholder)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Icon(
                painterResource(R.drawable.ic_wx_partly_cloudy_day),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(72.dp),
            )
            Text(stringResource(R.string.onb_title), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.onb_subtitle), color = TextSecondary, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(4.dp))

            Step(
                icon = R.drawable.ic_pin,
                title = stringResource(R.string.onb_location_title),
                description = stringResource(R.string.onb_location_desc),
                done = locationGranted,
                action = stringResource(R.string.allow),
            ) {
                locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Step(
                    icon = R.drawable.ic_bell,
                    title = stringResource(R.string.onb_notifications_title),
                    description = stringResource(R.string.onb_notifications_desc),
                    done = notificationsGranted,
                    action = stringResource(R.string.allow),
                ) { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            Step(
                icon = R.drawable.ic_rocket,
                title = stringResource(R.string.onb_autostart_title),
                description = stringResource(R.string.onb_autostart_desc),
                done = autostartOpened,
                action = stringResource(R.string.open),
            ) {
                XiaomiSettings.openAutostart(context)
                autostartOpened = true
            }
            Step(
                icon = R.drawable.ic_battery,
                title = stringResource(R.string.onb_battery_title),
                description = stringResource(R.string.onb_battery_desc),
                done = batteryOpened || batteryExempt,
                action = stringResource(R.string.open),
            ) {
                XiaomiSettings.openBatterySaver(context)
                batteryOpened = true
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.finish(onDone) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B2A55)),
            ) {
                Text(stringResource(R.string.get_started), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Step(icon: Int, title: String, description: String, done: Boolean, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x24FFFFFF))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x26FFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(description, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(10.dp))
        if (done) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF8BE3A9), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.done), color = Color(0xFF8BE3A9), fontSize = 13.sp)
            }
        } else {
            FilledTonalButton(onClick = onClick) { Text(action) }
        }
    }
}
