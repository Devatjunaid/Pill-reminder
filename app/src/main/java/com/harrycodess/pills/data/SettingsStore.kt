package com.harrycodess.pills.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

data class AppSettings(
    val snoozeMinutes: Int = 10,
    val defaultLowThreshold: Int = 7,
    val dailyLowStockReminder: Boolean = true,
    /** Minutes after midnight for the daily low-stock reminder. */
    val lowStockMinuteOfDay: Int = 10 * 60,
    val askedNotificationPermission: Boolean = false,
    /** Minutes after a missed reminder to remind again; 0 turns follow-ups off. */
    val followUpMinutes: Int = 30,
    /** How many follow-ups to send for one dose. */
    val followUpCount: Int = 2,
) {
    val lowStockTime: LocalTime get() = LocalTime.of(lowStockMinuteOfDay / 60, lowStockMinuteOfDay % 60)
}

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val snooze = intPreferencesKey("snooze_minutes")
        val threshold = intPreferencesKey("default_low_threshold")
        val daily = booleanPreferencesKey("daily_low_stock")
        val lowTime = intPreferencesKey("low_stock_minute")
        val asked = booleanPreferencesKey("asked_notification_permission")
        val followUp = intPreferencesKey("follow_up_minutes")
        val followUpCount = intPreferencesKey("follow_up_count")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[Keys.snooze] = next.snoozeMinutes
            prefs[Keys.threshold] = next.defaultLowThreshold
            prefs[Keys.daily] = next.dailyLowStockReminder
            prefs[Keys.lowTime] = next.lowStockMinuteOfDay
            prefs[Keys.asked] = next.askedNotificationPermission
            prefs[Keys.followUp] = next.followUpMinutes
            prefs[Keys.followUpCount] = next.followUpCount
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            snoozeMinutes = this[Keys.snooze] ?: d.snoozeMinutes,
            defaultLowThreshold = this[Keys.threshold] ?: d.defaultLowThreshold,
            dailyLowStockReminder = this[Keys.daily] ?: d.dailyLowStockReminder,
            lowStockMinuteOfDay = this[Keys.lowTime] ?: d.lowStockMinuteOfDay,
            askedNotificationPermission = this[Keys.asked] ?: d.askedNotificationPermission,
            followUpMinutes = this[Keys.followUp] ?: d.followUpMinutes,
            followUpCount = this[Keys.followUpCount] ?: d.followUpCount,
        )
    }
}
