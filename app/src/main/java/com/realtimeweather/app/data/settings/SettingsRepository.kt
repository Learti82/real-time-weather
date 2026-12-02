package com.realtimeweather.app.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.realtimeweather.app.core.format.TemperatureUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class AppSettings(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val onboardingDone: Boolean = false,
    val severeAlertsEnabled: Boolean = true,
    /** False after the user removed the GPS city; "Use my current location" turns it back on. */
    val followLocation: Boolean = true,
)

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val UNIT = stringPreferencesKey("temperature_unit")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val SEVERE_ALERTS = booleanPreferencesKey("severe_alerts")
        val SENT_ALERTS = stringSetPreferencesKey("sent_alert_keys")
        val FOLLOW_LOCATION = booleanPreferencesKey("follow_location")
    }

    val settings: Flow<AppSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            AppSettings(
                temperatureUnit = prefs[Keys.UNIT]
                    ?.let { runCatching { TemperatureUnit.valueOf(it) }.getOrNull() }
                    ?: TemperatureUnit.CELSIUS,
                onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
                severeAlertsEnabled = prefs[Keys.SEVERE_ALERTS] ?: true,
                followLocation = prefs[Keys.FOLLOW_LOCATION] ?: true,
            )
        }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        dataStore.edit { it[Keys.UNIT] = unit.name }
    }

    suspend fun setOnboardingDone(done: Boolean = true) {
        dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setSevereAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SEVERE_ALERTS] = enabled }
    }

    suspend fun setFollowLocation(enabled: Boolean) {
        dataStore.edit { it[Keys.FOLLOW_LOCATION] = enabled }
    }

    /** Returns true if [key] was not sent before (and records it). Keeps the set small. */
    suspend fun markAlertSent(key: String): Boolean {
        var isNew = false
        dataStore.edit { prefs ->
            val sent = prefs[Keys.SENT_ALERTS].orEmpty()
            isNew = key !in sent
            if (isNew) prefs[Keys.SENT_ALERTS] = (sent.toList().takeLast(40) + key).toSet()
        }
        return isNew
    }
}
