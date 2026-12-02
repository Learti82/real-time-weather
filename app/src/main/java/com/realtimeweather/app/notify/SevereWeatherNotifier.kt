package com.realtimeweather.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.realtimeweather.app.MainActivity
import com.realtimeweather.app.R
import com.realtimeweather.app.core.format.TimeFormat
import com.realtimeweather.app.core.format.Units
import com.realtimeweather.app.data.settings.SettingsRepository
import com.realtimeweather.app.domain.City
import com.realtimeweather.app.domain.SevereAlert
import com.realtimeweather.app.domain.SevereWeatherRules
import com.realtimeweather.app.domain.WeatherBundle
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** Optional notifications for extreme cold, strong gusts and heavy precipitation / thunder. */
@Singleton
class SevereWeatherNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    suspend fun checkAndNotify(city: City, bundle: WeatherBundle) {
        val prefs = settings.current()
        if (!prefs.severeAlertsEnabled || !canNotify()) return
        val now = TimeFormat.nowAt(bundle.timezone, bundle.utcOffsetSeconds)
        val cityName = city.name.ifBlank { context.getString(R.string.my_location) }
        SevereWeatherRules.evaluate(bundle, now).forEach { alert ->
            if (!settings.markAlertSent("${city.id}-${alert.key}")) return@forEach
            val (title, text) = when (alert) {
                is SevereAlert.ExtremeCold -> context.getString(R.string.alert_cold_title, cityName) to
                    context.getString(R.string.alert_cold_text, Units.temperature(alert.temperature, prefs.temperatureUnit))
                is SevereAlert.StrongGusts -> context.getString(R.string.alert_wind_title, cityName) to
                    context.getString(R.string.alert_wind_text, alert.gustKmh.roundToInt())
                is SevereAlert.SevereCondition -> context.getString(
                    R.string.alert_condition_title,
                    context.getString(alert.condition.label),
                    cityName,
                ) to context.getString(R.string.alert_condition_text, alert.at.format(TimeFormat.HOUR_MINUTE))
            }
            post(alert.key.hashCode() + city.id.toInt(), title, text)
        }
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @android.annotation.SuppressLint("MissingPermission")
    private fun post(id: Int, title: String, text: String) {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_weather)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    companion object {
        const val CHANNEL_ID = "severe_weather"

        fun createChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = context.getString(R.string.channel_alerts_desc) }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
