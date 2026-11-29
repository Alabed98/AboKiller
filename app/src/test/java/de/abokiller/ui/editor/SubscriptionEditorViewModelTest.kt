package de.abokiller.ui.editor

import androidx.lifecycle.SavedStateHandle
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
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.SaveSubscriptionUseCase
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import de.abokiller.ui.MainDispatcherRule
import de.abokiller.ui.navigation.AboKillerRoutes
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class SubscriptionEditorViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-06-01T08:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `EuroPriceParser parses comma and dot formats and rejects invalid inputs`() {
        assertThat(EuroPriceParser.parse("9,99")).isEqualTo(EuroPriceParser.Result.Valid(999L))
        assertThat(EuroPriceParser.parse("9.99")).isEqualTo(EuroPriceParser.Result.Valid(999L))
        assertThat(EuroPriceParser.parse("12,5")).isEqualTo(EuroPriceParser.Result.Valid(1250L))
        assertThat(EuroPriceParser.parse("0")).isEqualTo(EuroPriceParser.Result.Valid(0L))
        assertThat(EuroPriceParser.parse("-5,00")).isEqualTo(EuroPriceParser.Result.Negative)
        assertThat(EuroPriceParser.parse("9,999")).isEqualTo(EuroPriceParser.Result.Invalid)
        assertThat(EuroPriceParser.parse("abc")).isEqualTo(EuroPriceParser.Result.Invalid)
        assertThat(EuroPriceParser.parse("1000000,00")).isEqualTo(EuroPriceParser.Result.TooHigh)
    }

    @Test
    fun `updates live cost preview and marks unsaved changes on input`() = runTest {
        val viewModel = createViewModel()

        assertThat(viewModel.uiState.value.hasUnsavedChanges).isFalse()

        viewModel.onNameChanged("Netflix")
        viewModel.onPriceChanged("120,00")
        viewModel.onBillingIntervalChanged(BillingInterval.YEARLY)

        val state = viewModel.uiState.value
        assertThat(state.hasUnsavedChanges).isTrue()
        assertThat(state.previewMonthlyCents).isEqualTo(1000L)
        assertThat(state.previewYearlyCents).isEqualTo(12000L)
    }

    @Test
    fun `expands optional section and exposes url error on invalid cancellation url`() = runTest {
        val viewModel = createViewModel()

        viewModel.onNameChanged("Streaming")
        viewModel.onPriceChanged("9,99")
        viewModel.onCancellationUrlChanged("http://insecure.example.com")

        viewModel.save(notificationsCurrentlyGranted = true, requiresRuntimePermission = true)

        val state = viewModel.uiState.value
        assertThat(state.cancellationUrlError).isEqualTo(EditorUrlError.INVALID)
        assertThat(state.optionalSectionExpanded).isTrue()
    }

    @Test
    fun `emits SavedNeedsNotificationPermission on API 33+ for first active subscription with deadline`() = runTest {
        val repo = FakeSubscriptionRepo()
        val prefs = FakePreferencesRepo(UserPreferences(notificationPermissionPromptShown = false))
        val viewModel = createViewModel(repo = repo, prefs = prefs)
        val deadline = LocalDate.of(2026, 9, 1)

        viewModel.onNameChanged("Fitnessstudio")
        viewModel.onPriceChanged("34,90")
        viewModel.onDateSelected(EditorDateField.CANCELLATION_DEADLINE, deadline)

        viewModel.events.test {
            viewModel.save(
                notificationsCurrentlyGranted = false,
                requiresRuntimePermission = true,
            )
            val event = awaitItem()
            assertThat(event).isEqualTo(
                SubscriptionEditorEvent.SavedNeedsNotificationPermission(
                    subscriptionName = "Fitnessstudio",
                    deadline = deadline,
                ),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `switching to trial applies 3-1-0 reminder preset unless manually edited`() = runTest {
        val viewModel = createViewModel()

        // Standard für reguläres Abo: 30, 14, 3
        assertThat(viewModel.uiState.value.isTrial).isFalse()
        assertThat(viewModel.uiState.value.reminderDaysBefore).containsExactly(30, 14, 3)

        // Umschalten auf Probeabo setzt 3, 1, 0 und zeigt Preset-Hinweis
        viewModel.onTrialModeChanged(true)
        assertThat(viewModel.uiState.value.isTrial).isTrue()
        assertThat(viewModel.uiState.value.reminderDaysBefore).containsExactly(3, 1, 0)
        assertThat(viewModel.uiState.value.showTrialPresetAppliedHint).isTrue()

        // Zurück auf reguläres Abo stellt Standard-Preset wieder her
        viewModel.onTrialModeChanged(false)
        assertThat(viewModel.uiState.value.reminderDaysBefore).containsExactly(30, 14, 3)
        assertThat(viewModel.uiState.value.showTrialPresetAppliedHint).isFalse()

        // Manuelle Änderung verhindert späteres automatisches Überschreiben
        viewModel.onToggleReminderDay(7)
        assertThat(viewModel.uiState.value.reminderDaysManuallyEdited).isTrue()
        viewModel.onTrialModeChanged(true)
        assertThat(viewModel.uiState.value.reminderDaysBefore).containsExactly(30, 14, 7, 3)
        assertThat(viewModel.uiState.value.showTrialPresetAppliedHint).isFalse()
    }

    @Test
    fun `trial quick date chips set deadline relative to injected clock`() = runTest {
        val viewModel = createViewModel()
        viewModel.onTrialModeChanged(true)

        viewModel.onSelectTrialQuickDays(7)
        assertThat(viewModel.uiState.value.cancellationDeadline).isEqualTo(LocalDate.of(2026, 6, 8))

        viewModel.onSelectTrialQuickDays(14)
        assertThat(viewModel.uiState.value.cancellationDeadline).isEqualTo(LocalDate.of(2026, 6, 15))

        viewModel.onSelectTrialQuickDays(30)
        assertThat(viewModel.uiState.value.cancellationDeadline).isEqualTo(LocalDate.of(2026, 7, 1))
    }

    @Test
    fun `monthly cancellable preserves existing deadline and resets when switching to trial`() = runTest {
        val viewModel = createViewModel()
        val deadline = LocalDate.of(2026, 9, 1)

        viewModel.onDateSelected(EditorDateField.CANCELLATION_DEADLINE, deadline)
        viewModel.onMonthlyCancellableChanged(true)

        assertThat(viewModel.uiState.value.isMonthlyCancellable).isTrue()
        assertThat(viewModel.uiState.value.cancellationDeadline).isEqualTo(deadline)
        assertThat(viewModel.uiState.value.hasUnsavedChanges).isTrue()

        // Wechsel auf Probeabo setzt monatlich kündbar sauber zurück
        viewModel.onTrialModeChanged(true)
        assertThat(viewModel.uiState.value.isTrial).isTrue()
        assertThat(viewModel.uiState.value.isMonthlyCancellable).isFalse()
    }

    @Test
    fun `expands optional section on invalid cancellation email or overlong customer number`() = runTest {
        val viewModel = createViewModel()
        viewModel.onNameChanged("Streaming")
        viewModel.onPriceChanged("9,99")
        viewModel.onCancellationEmailChanged("invalid@localhost")
        viewModel.onCustomerNumberChanged("X".repeat(65))

        viewModel.save(notificationsCurrentlyGranted = true, requiresRuntimePermission = true)

        val state = viewModel.uiState.value
        assertThat(state.cancellationEmailError).isTrue()
        assertThat(state.customerNumberError).isEqualTo(EditorTextError.TOO_LONG)
        assertThat(state.optionalSectionExpanded).isTrue()
    }

    @Test
    fun `loads existing subscription in edit mode with optional section expanded when fields are filled`() = runTest {
        val existing = Subscription(
            id = 5L,
            uuid = "uuid-5",
            name = "Mobilfunk",
            provider = "Telekom",
            category = SubscriptionCategory.TELECOM,
            priceCents = 2995L,
            billingInterval = BillingInterval.MONTHLY,
            cancellationDeadline = LocalDate.of(2026, 11, 15),
        )
        val repo = FakeSubscriptionRepo(listOf(existing))
        val viewModel = createViewModel(
            savedStateHandle = SavedStateHandle(mapOf(AboKillerRoutes.ARG_SUBSCRIPTION_ID to 5L)),
            repo = repo,
        )

        val state = viewModel.uiState.value
        assertThat(state.isEditMode).isTrue()
        assertThat(state.name).isEqualTo("Mobilfunk")
        assertThat(state.priceInput).isEqualTo("29,95")
        assertThat(state.provider).isEqualTo("Telekom")
        assertThat(state.optionalSectionExpanded).isTrue()
        assertThat(state.hasUnsavedChanges).isFalse()
    }

    private fun createViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        repo: FakeSubscriptionRepo = FakeSubscriptionRepo(),
        prefs: FakePreferencesRepo = FakePreferencesRepo(),
    ): SubscriptionEditorViewModel {
        val scheduler = NoOpReminderScheduler()
        return SubscriptionEditorViewModel(
            savedStateHandle = savedStateHandle,
            subscriptionRepository = repo,
            userPreferencesRepository = prefs,
            saveSubscriptionUseCase = SaveSubscriptionUseCase(
                subscriptionRepository = repo,
                userPreferencesRepository = prefs,
                reminderScheduler = scheduler,
                validateSubscriptionUseCase = ValidateSubscriptionUseCase(),
                clock = clock,
            ),
            calculateCostsUseCase = CalculateCostsUseCase(),
            clock = clock,
        )
    }

    private class FakeSubscriptionRepo(initial: List<Subscription> = emptyList()) : SubscriptionRepository {
        private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L
        private val items = LinkedHashMap<Long, Subscription>().apply {
            initial.forEach { put(it.id, it) }
        }
        private val flow = MutableStateFlow(items.values.toList())

        override fun observeAll(): Flow<List<Subscription>> = flow
        override fun observeByStatus(status: SubscriptionStatus): Flow<List<Subscription>> =
            flow.map { it.filter { s -> s.status == status } }

        override fun observeActive(): Flow<List<Subscription>> =
            observeByStatus(SubscriptionStatus.ACTIVE)

        override fun observeById(id: Long): Flow<Subscription?> =
            flow.map { it.firstOrNull { s -> s.id == id } }

        override suspend fun getById(id: Long): Subscription? = items[id]
        override suspend fun getAll(): List<Subscription> = items.values.toList()
        override suspend fun getAllActive(): List<Subscription> =
            items.values.filter { it.status == SubscriptionStatus.ACTIVE }

        override suspend fun upsert(subscription: Subscription): Long {
            val id = if (subscription.id > 0L) subscription.id else nextId++
            items[id] = subscription.copy(id = id)
            flow.value = items.values.toList()
            return id
        }

        override suspend fun importSubscriptions(
            subscriptions: List<Subscription>,
            mode: BackupImportMode,
        ): BackupImportResult = BackupImportResult(addedCount = 0, skippedCount = 0, mode = mode)

        override suspend fun updateStatus(id: Long, status: SubscriptionStatus, changedAt: Instant) {}
        override suspend fun deleteById(id: Long) {
            items.remove(id)
            flow.value = items.values.toList()
        }

        override suspend fun deleteAll() {
            items.clear()
            flow.value = emptyList()
        }
    }

    private class FakePreferencesRepo(
        initial: UserPreferences = UserPreferences(),
    ) : UserPreferencesRepository {
        private val state = MutableStateFlow(initial)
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
        override suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {}
        override suspend fun setLastUpdateCheckEpochMillis(epochMillis: Long) {}
        override suspend fun setDismissedUpdateVersionCode(versionCode: Int) {}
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
}
