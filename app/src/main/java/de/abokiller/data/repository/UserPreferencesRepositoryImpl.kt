package de.abokiller.data.repository

import de.abokiller.data.local.preferences.UserPreferencesDataStore
import de.abokiller.domain.model.AppLockTimeout
import de.abokiller.domain.model.ThemeMode
import de.abokiller.domain.model.UserPreferences
import de.abokiller.domain.repository.UserPreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Repository-Implementierung für lokale App-Einstellungen auf Basis von [UserPreferencesDataStore].
 */
@Singleton
class UserPreferencesRepositoryImpl @Inject constructor(
    private val dataStore: UserPreferencesDataStore,
) : UserPreferencesRepository {

    override fun observePreferences(): Flow<UserPreferences> =
        dataStore.userPreferences.distinctUntilChanged()

    override suspend fun getPreferences(): UserPreferences =
        dataStore.userPreferences.first()

    override suspend fun updateDefaultReminderTime(hour: Int, minute: Int) {
        dataStore.updateDefaultReminderTime(hour = hour, minute = minute)
    }

    override suspend fun updateDefaultReminderDays(days: List<Int>) {
        dataStore.updateDefaultReminderDays(days)
    }

    override suspend fun setNotificationPermissionPromptShown(shown: Boolean) {
        dataStore.setNotificationPermissionPromptShown(shown)
    }

    override suspend fun setBatteryOptimizationHintDismissed(dismissed: Boolean) {
        dataStore.setBatteryOptimizationHintDismissed(dismissed)
    }

    override suspend fun updateThemeMode(themeMode: ThemeMode) {
        dataStore.updateThemeMode(themeMode)
    }

    override suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.setDynamicColorEnabled(enabled)
    }

    override suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        dataStore.setAutoUpdateCheckEnabled(enabled)
    }

    override suspend fun setLastUpdateCheckEpochMillis(epochMillis: Long) {
        dataStore.setLastUpdateCheckEpochMillis(epochMillis)
    }

    override suspend fun setDismissedUpdateVersionCode(versionCode: Int) {
        dataStore.setDismissedUpdateVersionCode(versionCode)
    }

    override suspend fun setScreenProtectionEnabled(enabled: Boolean) {
        dataStore.setScreenProtectionEnabled(enabled)
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.setAppLockEnabled(enabled)
    }

    override suspend fun setAppLockTimeout(timeout: AppLockTimeout) {
        dataStore.setAppLockTimeout(timeout)
    }

    override suspend fun resetAll() {
        dataStore.clearAll()
    }
}
