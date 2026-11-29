package de.abokiller.ui.dashboard

import android.content.Context
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.abokiller.data.export.BackupImportMode
import de.abokiller.data.export.BackupImportResult
import de.abokiller.domain.model.AppLockTimeout
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.model.ThemeMode
import de.abokiller.domain.model.UserPreferences
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.EvaluateDeadlineUseCase
import de.abokiller.ui.MainDispatcherRule
import de.abokiller.ui.navigation.SubscriptionTab
import de.abokiller.update.UpdateCheckStatus
import de.abokiller.update.UpdateController
import de.abokiller.update.UpdateManifest
import de.abokiller.update.UpdateSheetState
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class DashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-06-01T08:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `excludes inactive subscriptions from costs and deadlines and limits upcoming list to top 3`() = runTest {
        val repo = InMemorySubscriptionRepository(
            listOf(
                sub(id = 1L, name = "Abo D", priceCents = 1000L, deadline = LocalDate.of(2026, 9, 1)),
                sub(id = 2L, name = "Abo A", priceCents = 2000L, deadline = LocalDate.of(2026, 6, 5)),
                sub(id = 3L, name = "Abo C", priceCents = 1500L, deadline = LocalDate.of(2026, 7, 1)),
                sub(id = 4L, name = "Abo B", priceCents = 500L, deadline = LocalDate.of(2026, 6, 15)),
                sub(id = 5L, name = "Ohne Termin", priceCents = 1000L, deadline = null),
                sub(
                    id = 6L,
                    name = "Gekündigt",
                    priceCents = 9900L,
                    deadline = LocalDate.of(2026, 6, 2),
                    status = SubscriptionStatus.CANCELLED,
                ),
                sub(
                    id = 7L,
                    name = "Pausiert",
                    priceCents = 4900L,
                    deadline = LocalDate.of(2026, 6, 3),
                    status = SubscriptionStatus.PAUSED,
                ),
            ),
        )

        val viewModel = DashboardViewModel(
            subscriptionRepository = repo,
            userPreferencesRepository = FakePrefsRepository(),
            calculateCostsUseCase = CalculateCostsUseCase(),
            evaluateDeadlineUseCase = EvaluateDeadlineUseCase(clock),
            updateController = NoOpUpdateController(),
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.isLoading).isFalse()
            assertThat(state.totalSubscriptionCount).isEqualTo(7)
            assertThat(state.activeSubscriptionCount).isEqualTo(5)
            assertThat(state.inactiveSubscriptionCount).isEqualTo(2)
            assertThat(state.preferredInactiveTab).isEqualTo(SubscriptionTab.ARCHIVE)
            assertThat(state.missingDeadlineCount).isEqualTo(1)
            assertThat(state.hasDeadlineWithin30Days).isTrue()
            assertThat(state.hasActiveRemindersConfigured).isTrue()
            assertThat(state.costSummary.monthlyTotalCents).isEqualTo(6000L)
            assertThat(state.upcomingDeadlines.map { it.subscription.name })
                .containsExactly("Abo A", "Abo B", "Abo C")
                .inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `prefers paused tab when only paused inactive subscriptions exist`() = runTest {
        val repo = InMemorySubscriptionRepository(
            listOf(
                sub(
                    id = 1L,
                    name = "Pausiertes Abo",
                    priceCents = 1999L,
                    deadline = null,
                    status = SubscriptionStatus.PAUSED,
                ),
            ),
        )
        val viewModel = DashboardViewModel(
            subscriptionRepository = repo,
            userPreferencesRepository = FakePrefsRepository(),
            calculateCostsUseCase = CalculateCostsUseCase(),
            evaluateDeadlineUseCase = EvaluateDeadlineUseCase(clock),
            updateController = NoOpUpdateController(),
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.activeSubscriptionCount).isEqualTo(0)
            assertThat(state.inactiveSubscriptionCount).isEqualTo(1)
            assertThat(state.preferredInactiveTab).isEqualTo(SubscriptionTab.PAUSED)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `does not count monthly-cancellable active subscriptions as missing deadline`() = runTest {
        val repo = InMemorySubscriptionRepository(
            listOf(
                sub(
                    id = 1L,
                    name = "Spotify",
                    priceCents = 1099L,
                    deadline = null,
                    isMonthlyCancellable = true,
                ),
                sub(
                    id = 2L,
                    name = "Netflix",
                    priceCents = 1399L,
                    deadline = null,
                    isMonthlyCancellable = true,
                ),
            ),
        )
        val viewModel = DashboardViewModel(
            subscriptionRepository = repo,
            userPreferencesRepository = FakePrefsRepository(),
            calculateCostsUseCase = CalculateCostsUseCase(),
            evaluateDeadlineUseCase = EvaluateDeadlineUseCase(clock),
            updateController = NoOpUpdateController(),
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.activeSubscriptionCount).isEqualTo(2)
            assertThat(state.activeWithDeadlineCount).isEqualTo(0)
            assertThat(state.missingDeadlineCount).isEqualTo(0)
            assertThat(state.upcomingDeadlines).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun sub(
        id: Long,
        name: String,
        priceCents: Long,
        deadline: LocalDate?,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        isMonthlyCancellable: Boolean = false,
    ) = Subscription(
        id = id,
        name = name,
        category = SubscriptionCategory.STREAMING,
        priceCents = priceCents,
        billingInterval = BillingInterval.MONTHLY,
        status = status,
        cancellationDeadline = deadline,
        isMonthlyCancellable = isMonthlyCancellable,
    )

    private class InMemorySubscriptionRepository(
        initial: List<Subscription>,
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

    private class FakePrefsRepository : UserPreferencesRepository {
        private val state = MutableStateFlow(UserPreferences())
        override fun observePreferences(): Flow<UserPreferences> = state
        override suspend fun getPreferences(): UserPreferences = state.value
        override suspend fun updateDefaultReminderTime(hour: Int, minute: Int) {}
        override suspend fun updateDefaultReminderDays(days: List<Int>) {}
        override suspend fun setNotificationPermissionPromptShown(shown: Boolean) {
            state.value = state.value.copy(notificationPermissionPromptShown = shown)
        }

        override suspend fun setBatteryOptimizationHintDismissed(dismissed: Boolean) {}
        override suspend fun updateThemeMode(themeMode: ThemeMode) {}
        override suspend fun setDynamicColorEnabled(enabled: Boolean) {}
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

    private class NoOpUpdateController : UpdateController {
        override val checkStatus: StateFlow<UpdateCheckStatus> = MutableStateFlow(UpdateCheckStatus.Idle)
        override val sheetState: StateFlow<UpdateSheetState?> = MutableStateFlow(null)
        override val installedVersionName: String = "1.0.0"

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
