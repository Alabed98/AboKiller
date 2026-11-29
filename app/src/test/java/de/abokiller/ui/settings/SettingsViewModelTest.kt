package de.abokiller.ui.settings

import android.content.Context
import android.content.ContextWrapper
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.abokiller.data.export.BackupFileManager
import de.abokiller.data.export.BackupImportMode
import de.abokiller.data.export.BackupImportResult
import de.abokiller.data.export.CsvExportFileManager
import de.abokiller.domain.model.AppLockTimeout
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.model.ThemeMode
import de.abokiller.domain.model.UserPreferences
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UpdateCacheCleaner
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.DeleteAllDataUseCase
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import de.abokiller.notifications.NotificationPublisher
import de.abokiller.security.BiometricAuthManager
import de.abokiller.ui.MainDispatcherRule
import de.abokiller.update.UpdateCheckStatus
import de.abokiller.update.UpdateController
import de.abokiller.update.UpdateManifest
import de.abokiller.update.UpdateSheetState
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-06-01T08:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `exposes privacy-first opt-in defaults for auto update check, screen protection and app lock`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.preferences.autoUpdateCheckEnabled).isFalse()
            assertThat(state.preferences.screenProtectionEnabled).isFalse()
            assertThat(state.preferences.appLockEnabled).isFalse()
            assertThat(state.preferences.appLockTimeout).isEqualTo(AppLockTimeout.IMMEDIATE)
            assertThat(state.isCsvExportBusy).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setAppLockEnabled updates appLockEnabled preference in uiState`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            val initial = awaitItem()
            assertThat(initial.preferences.appLockEnabled).isFalse()

            viewModel.setAppLockEnabled(true)
            val enabledState = awaitItem()
            assertThat(enabledState.preferences.appLockEnabled).isTrue()

            viewModel.setAppLockEnabled(false)
            val disabledState = awaitItem()
            assertThat(disabledState.preferences.appLockEnabled).isFalse()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setAppLockTimeout updates appLockTimeout preference in uiState`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            val initial = awaitItem()
            assertThat(initial.preferences.appLockTimeout).isEqualTo(AppLockTimeout.IMMEDIATE)

            viewModel.setAppLockTimeout(AppLockTimeout.ONE_MINUTE)
            assertThat(awaitItem().preferences.appLockTimeout).isEqualTo(AppLockTimeout.ONE_MINUTE)

            viewModel.setAppLockTimeout(AppLockTimeout.FIVE_MINUTES)
            assertThat(awaitItem().preferences.appLockTimeout).isEqualTo(AppLockTimeout.FIVE_MINUTES)

            viewModel.setAppLockTimeout(AppLockTimeout.IMMEDIATE)
            assertThat(awaitItem().preferences.appLockTimeout).isEqualTo(AppLockTimeout.IMMEDIATE)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `buildSuggestedCsvFileName uses current date from injected clock`() {
        val viewModel = createViewModel()

        assertThat(viewModel.buildSuggestedCsvFileName()).isEqualTo("AboCheck-Export-2026-06-01.csv")
    }

    @Test
    fun `setScreenProtectionEnabled updates screenProtectionEnabled preference in uiState`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            val initial = awaitItem()
            assertThat(initial.preferences.screenProtectionEnabled).isFalse()

            viewModel.setScreenProtectionEnabled(true)
            val enabledState = awaitItem()
            assertThat(enabledState.preferences.screenProtectionEnabled).isTrue()

            viewModel.setScreenProtectionEnabled(false)
            val disabledState = awaitItem()
            assertThat(disabledState.preferences.screenProtectionEnabled).isFalse()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setAutoUpdateCheckEnabled updates autoUpdateCheckEnabled preference in uiState`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            val initial = awaitItem()
            assertThat(initial.preferences.autoUpdateCheckEnabled).isFalse()

            viewModel.setAutoUpdateCheckEnabled(true)
            val enabledState = awaitItem()
            assertThat(enabledState.preferences.autoUpdateCheckEnabled).isTrue()

            viewModel.setAutoUpdateCheckEnabled(false)
            val disabledState = awaitItem()
            assertThat(disabledState.preferences.autoUpdateCheckEnabled).isFalse()

            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun createViewModel(
        prefsRepo: FakePrefsRepository = FakePrefsRepository(),
        subscriptionRepo: InMemorySubscriptionRepository = InMemorySubscriptionRepository(),
    ): SettingsViewModel {
        val stubContext = ContextWrapper(null)
        val reminderScheduler = NoOpReminderScheduler()
        return SettingsViewModel(
            userPreferencesRepository = prefsRepo,
            subscriptionRepository = subscriptionRepo,
            deleteAllDataUseCase = DeleteAllDataUseCase(
                subscriptionRepository = subscriptionRepo,
                userPreferencesRepository = prefsRepo,
                reminderScheduler = reminderScheduler,
                updateCacheCleaner = NoOpUpdateCacheCleaner(),
            ),
            updateController = NoOpUpdateController(),
            backupFileManager = BackupFileManager(
                context = stubContext,
                subscriptionRepository = subscriptionRepo,
                userPreferencesRepository = prefsRepo,
                reminderScheduler = reminderScheduler,
                validateSubscriptionUseCase = ValidateSubscriptionUseCase(),
                clock = clock,
                ioDispatcher = mainDispatcherRule.testDispatcher,
            ),
            csvExportFileManager = CsvExportFileManager(
                context = stubContext,
                subscriptionRepository = subscriptionRepo,
                calculateCostsUseCase = CalculateCostsUseCase(),
                clock = clock,
                ioDispatcher = mainDispatcherRule.testDispatcher,
            ),
            notificationPublisher = NotificationPublisher(
                context = stubContext,
                clock = clock,
            ),
            biometricAuthManager = BiometricAuthManager(),
        )
    }

    private class InMemorySubscriptionRepository(
        initial: List<Subscription> = emptyList(),
    ) : SubscriptionRepository {
        private val flow = MutableStateFlow(initial)
        override fun observeAll(): Flow<List<Subscription>> = flow
        override fun observeByStatus(status: SubscriptionStatus): Flow<List<Subscription>> =
            flow.map { list -> list.filter { it.status == status } }

        override fun observeActive(): Flow<List<Subscription>> =
            observeByStatus(SubscriptionStatus.ACTIVE)

        override fun observeById(id: Long): Flow<Subscription?> =
            flow.map { list -> list.firstOrNull { it.id == id } }

        override suspend fun getById(id: Long): Subscription? =
            flow.value.firstOrNull { it.id == id }

        override suspend fun getAll(): List<Subscription> = flow.value

        override suspend fun getAllActive(): List<Subscription> =
            flow.value.filter { it.status == SubscriptionStatus.ACTIVE }

        override suspend fun upsert(subscription: Subscription): Long = subscription.id
        override suspend fun importSubscriptions(
            subscriptions: List<Subscription>,
            mode: BackupImportMode,
        ): BackupImportResult = BackupImportResult(addedCount = 0, skippedCount = 0, mode = mode)

        override suspend fun updateStatus(id: Long, status: SubscriptionStatus, changedAt: Instant) {}
        override suspend fun deleteById(id: Long) {}
        override suspend fun deleteAll() {
            flow.value = emptyList()
        }
    }

    private class FakePrefsRepository(
        initial: UserPreferences = UserPreferences(),
    ) : UserPreferencesRepository {
        private val state = MutableStateFlow(initial)
        override fun observePreferences(): Flow<UserPreferences> = state
        override suspend fun getPreferences(): UserPreferences = state.value
        override suspend fun updateDefaultReminderTime(hour: Int, minute: Int) {
            state.value = state.value.copy(defaultReminderHour = hour, defaultReminderMinute = minute)
        }

        override suspend fun updateDefaultReminderDays(days: List<Int>) {
            state.value = state.value.copy(defaultReminderDays = days)
        }

        override suspend fun setNotificationPermissionPromptShown(shown: Boolean) {
            state.value = state.value.copy(notificationPermissionPromptShown = shown)
        }

        override suspend fun setBatteryOptimizationHintDismissed(dismissed: Boolean) {
            state.value = state.value.copy(batteryOptimizationHintDismissed = dismissed)
        }

        override suspend fun updateThemeMode(themeMode: ThemeMode) {
            state.value = state.value.copy(themeMode = themeMode)
        }

        override suspend fun setDynamicColorEnabled(enabled: Boolean) {
            state.value = state.value.copy(dynamicColorEnabled = enabled)
        }

        override suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
            state.value = state.value.copy(autoUpdateCheckEnabled = enabled)
        }

        override suspend fun setLastUpdateCheckEpochMillis(epochMillis: Long) {
            state.value = state.value.copy(lastUpdateCheckEpochMillis = epochMillis)
        }

        override suspend fun setDismissedUpdateVersionCode(versionCode: Int) {
            state.value = state.value.copy(dismissedUpdateVersionCode = versionCode)
        }

        override suspend fun setScreenProtectionEnabled(enabled: Boolean) {
            state.value = state.value.copy(screenProtectionEnabled = enabled)
        }

        override suspend fun setAppLockEnabled(enabled: Boolean) {
            state.value = state.value.copy(appLockEnabled = enabled)
        }

        override suspend fun setAppLockTimeout(timeout: AppLockTimeout) {
            state.value = state.value.copy(appLockTimeout = timeout)
        }

        override suspend fun resetAll() {
            state.value = UserPreferences()
        }
    }

    private class NoOpReminderScheduler : ReminderScheduler {
        override suspend fun scheduleForSubscription(
            subscription: Subscription,
            defaultReminderHour: Int,
            defaultReminderMinute: Int,
        ) {}

        override suspend fun cancelForSubscription(subscriptionId: Long) {}
        override suspend fun cancelAll() {}
        override suspend fun rescheduleAll(
            subscriptions: List<Subscription>,
            defaultReminderHour: Int,
            defaultReminderMinute: Int,
        ) {}
    }

    private class NoOpUpdateCacheCleaner : UpdateCacheCleaner {
        override suspend fun clearUpdateCache() {}
    }

    private class NoOpUpdateController : UpdateController {
        override val checkStatus: StateFlow<UpdateCheckStatus> = MutableStateFlow(UpdateCheckStatus.Idle)
        override val sheetState: StateFlow<UpdateSheetState?> = MutableStateFlow(null)
        override val installedVersionName: String = "1.2.0"

        override fun checkForUpdatesIfDue() {}
        override fun checkForUpdatesManually() {}
        override fun openUpdateSheet(manifest: UpdateManifest) {}
        override fun dismissUpdateSheet() {}
        override fun dismissBannerForCurrentUpdate() {}
        override fun startDownloadAndVerify() {}
        override fun cancelDownload() {}
        override fun onResumeCheckInstallPermission(activityContext: Context) {}
        override fun launchInstallIntent(launchContext: Context): Boolean = false
        override fun openUnknownSourcesSettings(activityContext: Context) {}
    }
}
