package com.paincave.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.paincave.app.domain.model.HeartRateZoneConfig
import com.paincave.app.domain.model.ZoneRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "paincave_prefs")

data class UserSettings(
    val maxHr: Int = 189,
    val restHr: Int = 55,
    val customZones: Map<String, ZoneRange> = emptyMap(),
    val isDarkMode: Boolean = true,
    val voiceEnabled: Boolean = true,
    val zoneAlertsEnabled: Boolean = true,
    val hydrationIntervalMin: Int = 20,
    val cycleAnchorDate: String = LocalDate.now().toString(),
    val cycleAnchorDay: Int = 1,
    val lastBleDeviceAddress: String? = null,
    val lastBleDeviceName: String? = null
) {
    val zoneConfig: HeartRateZoneConfig
        get() = HeartRateZoneConfig(
            maxHr = maxHr,
            restHr = restHr,
            customBounds = customZones
        )
}

class UserPreferences(private val context: Context) {

    private object Keys {
        val MAX_HR = intPreferencesKey("max_hr")
        val REST_HR = intPreferencesKey("rest_hr")
        val CUSTOM_ZONES_JSON = stringPreferencesKey("custom_zones_json")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val ZONE_ALERTS_ENABLED = booleanPreferencesKey("zone_alerts_enabled")
        val HYDRATION_INTERVAL_MIN = intPreferencesKey("hydration_interval_min")
        val CYCLE_ANCHOR_DATE = stringPreferencesKey("cycle_anchor_date")
        val CYCLE_ANCHOR_DAY = intPreferencesKey("cycle_anchor_day")
        val LAST_BLE_ADDRESS = stringPreferencesKey("last_ble_address")
        val LAST_BLE_NAME = stringPreferencesKey("last_ble_name")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val customZones = prefs[Keys.CUSTOM_ZONES_JSON]?.let { raw ->
            runCatching { roomJson.decodeFromString<Map<String, ZoneRange>>(raw) }.getOrNull()
        }.orEmpty()

        UserSettings(
            maxHr = prefs[Keys.MAX_HR] ?: 189,
            restHr = prefs[Keys.REST_HR] ?: 55,
            customZones = customZones,
            isDarkMode = prefs[Keys.DARK_MODE] ?: true,
            voiceEnabled = prefs[Keys.VOICE_ENABLED] ?: true,
            zoneAlertsEnabled = prefs[Keys.ZONE_ALERTS_ENABLED] ?: true,
            hydrationIntervalMin = prefs[Keys.HYDRATION_INTERVAL_MIN] ?: 20,
            cycleAnchorDate = prefs[Keys.CYCLE_ANCHOR_DATE] ?: LocalDate.now().toString(),
            cycleAnchorDay = prefs[Keys.CYCLE_ANCHOR_DAY] ?: 1,
            lastBleDeviceAddress = prefs[Keys.LAST_BLE_ADDRESS],
            lastBleDeviceName = prefs[Keys.LAST_BLE_NAME]
        )
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun updateHeartRateConfig(
        maxHr: Int,
        restHr: Int,
        customZones: Map<String, ZoneRange>
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAX_HR] = maxHr.coerceIn(130, 225)
            prefs[Keys.REST_HR] = restHr.coerceIn(30, 110)
            prefs[Keys.CUSTOM_ZONES_JSON] = roomJson.encodeToString(customZones)
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_ENABLED] = enabled }
    }

    suspend fun setZoneAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ZONE_ALERTS_ENABLED] = enabled }
    }

    suspend fun setHydrationInterval(minutes: Int) {
        context.dataStore.edit { it[Keys.HYDRATION_INTERVAL_MIN] = minutes.coerceIn(0, 60) }
    }

    suspend fun setCycleAnchor(anchorDate: String, anchorDay: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CYCLE_ANCHOR_DATE] = anchorDate
            prefs[Keys.CYCLE_ANCHOR_DAY] = anchorDay.coerceAtLeast(1)
        }
    }

    suspend fun setLastBleDevice(address: String?, name: String?) {
        context.dataStore.edit { prefs ->
            if (address.isNullOrBlank()) {
                prefs.remove(Keys.LAST_BLE_ADDRESS)
                prefs.remove(Keys.LAST_BLE_NAME)
            } else {
                prefs[Keys.LAST_BLE_ADDRESS] = address
                if (!name.isNullOrBlank()) prefs[Keys.LAST_BLE_NAME] = name
            }
        }
    }
}
