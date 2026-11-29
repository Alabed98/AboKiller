package de.abokiller.data.local.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import de.abokiller.domain.model.AppLockTimeout
import de.abokiller.domain.model.ThemeMode
import de.abokiller.domain.model.UserPreferences
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Lokaler Einstellungs-Speicher auf Basis von Jetpack DataStore (Preferences).
 * Enthält ausschließlich nicht-sensible App-Einstellungen und UI-/Prompt-Flags.
 */
@Singleton
class UserPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val userPreferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                defaultReminderHour = (prefs[Keys.DEFAULT_REMINDER_HOUR] ?: DEFAULT_REMINDER_HOUR)
                    .coerceIn(0, 23),
                defaultReminderMinute = (prefs[Keys.DEFAULT_REMINDER_MINUTE] ?: DEFAULT_REMINDER_MINUTE)
                    .coerceIn(0, 59),
                defaultReminderDays = parseReminderDays(prefs[Keys.DEFAULT_REMINDER_DAYS]),
                notificationPermissionPromptShown =
                    prefs[Keys.NOTIFICATION_PERMISSION_PROMPT_SHOWN] ?: false,
                batteryOptimizationHintDismissed =
                    prefs[Keys.BATTERY_OPTIMIZATION_HINT_DISMISSED] ?: false,
                themeMode = prefs[Keys.THEME_MODE]
                    ?.let { raw -> runCatching { ThemeMode.fromDbValue(raw) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: DEFAULT_DYNAMIC_COLOR_ENABLED,
                autoUpdateCheckEnabled =
                    prefs[Keys.AUTO_UPDATE_CHECK_ENABLED] ?: DEFAULT_AUTO_UPDATE_CHECK_ENABLED,
                lastUpdateCheckEpochMillis =
                    (prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MILLIS] ?: DEFAULT_LAST_UPDATE_CHECK_EPOCH_MILLIS)
                        .coerceAtLeast(0L),
                dismissedUpdateVersionCode =
                    (prefs[Keys.DISMISSED_UPDATE_VERSION_CODE] ?: DEFAULT_DISMISSED_UPDATE_VERSION_CODE)
                        .coerceAtLeast(0),
                screenProtectionEnabled =
                    prefs[Keys.SCREEN_PROTECTION_ENABLED] ?: DEFAULT_SCREEN_PROTECTION_ENABLED,
                appLockEnabled =
                    prefs[Keys.APP_LOCK_ENABLED] ?: DEFAULT_APP_LOCK_ENABLED,
                appLockTimeout = prefs[Keys.APP_LOCK_TIMEOUT]
                    ?.let { raw -> runCatching { AppLockTimeout.fromDbValue(raw) }.getOrNull() }
                    ?: DEFAULT_APP_LOCK_TIMEOUT,
            )
        }

    suspend fun updateDefaultReminderTime(hour: Int, minute: Int) {
        require(hour in 0..23) { "Erinnerungsstunde muss zwischen 0 und 23 liegen." }
        require(minute in 0..59) { "Erinnerungsminute muss zwischen 0 und 59 liegen." }
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_REMINDER_HOUR] = hour
            prefs[Keys.DEFAULT_REMINDER_MINUTE] = minute
        }
    }

    suspend fun updateDefaultReminderDays(days: List<Int>) {
        require(days.all { it >= 0 }) { "Vorlauftage dürfen nicht negativ sein." }
        val normalized = days.distinct().sortedDescending()
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_REMINDER_DAYS] = normalized.joinToString(separator = ",")
        }
    }

    suspend fun setNotificationPermissionPromptShown(shown: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PERMISSION_PROMPT_SHOWN] = shown
        }
    }

    suspend fun setBatteryOptimizationHintDismissed(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BATTERY_OPTIMIZATION_HINT_DISMISSED] = dismissed
        }
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.dbValue
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR_ENABLED] = enabled
        }
    }

    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATE_CHECK_ENABLED] = enabled
        }
    }

    suspend fun setLastUpdateCheckEpochMillis(epochMillis: Long) {
        require(epochMillis >= 0L) { "Zeitstempel der Update-Prüfung darf nicht negativ sein." }
        dataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MILLIS] = epochMillis
        }
    }

    suspend fun setDismissedUpdateVersionCode(versionCode: Int) {
        require(versionCode >= 0) { "VersionCode darf nicht negativ sein." }
        dataStore.edit { prefs ->
            prefs[Keys.DISMISSED_UPDATE_VERSION_CODE] = versionCode
        }
    }

    suspend fun setScreenProtectionEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SCREEN_PROTECTION_ENABLED] = enabled
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setAppLockTimeout(timeout: AppLockTimeout) {
        dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_TIMEOUT] = timeout.dbValue
        }
    }

    /**
     * Löscht alle gespeicherten App-Einstellungen (im Rahmen der vollständigen Datenlöschung).
     */
    suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun parseReminderDays(raw: String?): List<Int> {
        if (raw == null) return DEFAULT_REMINDER_DAYS
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { token -> token.trim().toIntOrNull()?.takeIf { it >= 0 } }
            .distinct()
            .sortedDescending()
    }

    companion object {
        const val PREFERENCES_NAME: String = "abo_killer_preferences"

        const val DEFAULT_REMINDER_HOUR: Int = 9
        const val DEFAULT_REMINDER_MINUTE: Int = 0
        const val DEFAULT_REMINDER_DAYS_CSV: String = "30,14,3"
        val DEFAULT_REMINDER_DAYS: List<Int> = listOf(30, 14, 3)
        const val DEFAULT_THEME_MODE: String = "SYSTEM"
        const val DEFAULT_DYNAMIC_COLOR_ENABLED: Boolean = false
        const val DEFAULT_AUTO_UPDATE_CHECK_ENABLED: Boolean = false
        const val DEFAULT_LAST_UPDATE_CHECK_EPOCH_MILLIS: Long = 0L
        const val DEFAULT_DISMISSED_UPDATE_VERSION_CODE: Int = 0
        const val DEFAULT_SCREEN_PROTECTION_ENABLED: Boolean = false
        const val DEFAULT_APP_LOCK_ENABLED: Boolean = false
        val DEFAULT_APP_LOCK_TIMEOUT: AppLockTimeout = AppLockTimeout.IMMEDIATE

        object Keys {
            val DEFAULT_REMINDER_HOUR = intPreferencesKey("default_reminder_hour")
            val DEFAULT_REMINDER_MINUTE = intPreferencesKey("default_reminder_minute")
            val DEFAULT_REMINDER_DAYS = stringPreferencesKey("default_reminder_days")
            val NOTIFICATION_PERMISSION_PROMPT_SHOWN =
                booleanPreferencesKey("notification_permission_prompt_shown")
            val BATTERY_OPTIMIZATION_HINT_DISMISSED =
                booleanPreferencesKey("battery_optimization_hint_dismissed")
            val THEME_MODE = stringPreferencesKey("theme_mode")
            val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
            val AUTO_UPDATE_CHECK_ENABLED = booleanPreferencesKey("auto_update_check_enabled")
            val LAST_UPDATE_CHECK_EPOCH_MILLIS = longPreferencesKey("last_update_check_epoch_millis")
            val DISMISSED_UPDATE_VERSION_CODE = intPreferencesKey("dismissed_update_version_code")
            val SCREEN_PROTECTION_ENABLED = booleanPreferencesKey("screen_protection_enabled")
            val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
            val APP_LOCK_TIMEOUT = stringPreferencesKey("app_lock_timeout")
        }
    }
}
