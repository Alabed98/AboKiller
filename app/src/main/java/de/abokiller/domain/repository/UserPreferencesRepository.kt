package de.abokiller.domain.repository

import de.abokiller.domain.model.AppLockTimeout
import de.abokiller.domain.model.ThemeMode
import de.abokiller.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

/**
 * Domänen-Port für lokale App- und Erinnerungs-Einstellungen.
 */
interface UserPreferencesRepository {
    fun observePreferences(): Flow<UserPreferences>
    suspend fun getPreferences(): UserPreferences
    suspend fun updateDefaultReminderTime(hour: Int, minute: Int)
    suspend fun updateDefaultReminderDays(days: List<Int>)
    suspend fun setNotificationPermissionPromptShown(shown: Boolean)
    suspend fun setBatteryOptimizationHintDismissed(dismissed: Boolean)
    suspend fun updateThemeMode(themeMode: ThemeMode)
    suspend fun setDynamicColorEnabled(enabled: Boolean)
    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean)
    suspend fun setLastUpdateCheckEpochMillis(epochMillis: Long)
    suspend fun setDismissedUpdateVersionCode(versionCode: Int)
    suspend fun setScreenProtectionEnabled(enabled: Boolean)
    suspend fun setAppLockEnabled(enabled: Boolean)
    suspend fun setAppLockTimeout(timeout: AppLockTimeout)
    suspend fun resetAll()
}
