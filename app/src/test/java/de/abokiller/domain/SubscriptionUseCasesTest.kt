package de.abokiller.domain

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
import de.abokiller.domain.model.ValidationError
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UpdateCacheCleaner
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.DeleteAllDataUseCase
import de.abokiller.domain.usecase.DeleteSubscriptionUseCase
import de.abokiller.domain.usecase.SaveSubscriptionResult
import de.abokiller.domain.usecase.SaveSubscriptionUseCase
import de.abokiller.domain.usecase.UpdateSubscriptionStatusUseCase
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class SubscriptionUseCasesTest {

    private val fixedInstant = Instant.parse("2026-06-01T08:00:00Z")
    private val clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)

    @Test
    fun `SaveSubscriptionUseCase cancels before scheduling for active subscription with deadline`() = runTest {
        val repo = FakeSubscriptionRepository()
        val prefs = FakeUserPreferencesRepository(UserPreferences(defaultReminderHour = 8, defaultReminderMinute = 30))
        val scheduler = FakeReminderScheduler()
        val useCase = SaveSubscriptionUseCase(repo, prefs, scheduler, ValidateSubscriptionUseCase(), clock)

        val result = useCase(
            Subscription(
                name = "  Spotify  ",
                category = SubscriptionCategory.STREAMING,
                priceCents = 1099L,
                billingInterval = BillingInterval.MONTHLY,
                cancellationDeadline = LocalDate.of(2026, 8, 1),
            ),
        )

        assertThat(result).isInstanceOf(SaveSubscriptionResult.Success::class.java)
        val saved = (result as SaveSubscriptionResult.Success).subscription
        assertThat(saved.id).isEqualTo(1L)
        assertThat(saved.uuid).isNotEmpty()
        assertThat(saved.name).isEqualTo("Spotify")
        assertThat(saved.createdAt).isEqualTo(fixedInstant)
        assertThat(saved.updatedAt).isEqualTo(fixedInstant)
        assertThat(scheduler.events).containsExactly(
            "CANCEL:1",
            "SCHEDULE:1@8:30",
        ).inOrder()
    }

    @Test
    fun `SaveSubscriptionUseCase aborts without touching repo or scheduler on validation error`() = runTest {
        val repo = FakeSubscriptionRepository()
        val prefs = FakeUserPreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val useCase = SaveSubscriptionUseCase(repo, prefs, scheduler, ValidateSubscriptionUseCase(), clock)

        val result = useCase(
            Subscription(
                name = "",
                category = SubscriptionCategory.OTHER,
                priceCents = -5L,
                billingInterval = BillingInterval.MONTHLY,
            ),
        )

        assertThat(result).isInstanceOf(SaveSubscriptionResult.ValidationFailed::class.java)
        val errors = (result as SaveSubscriptionResult.ValidationFailed).errors
        assertThat(errors).containsAtLeast(
            ValidationError.NAME_BLANK,
            ValidationError.PRICE_OUT_OF_RANGE,
        )
        assertThat(repo.items).isEmpty()
        assertThat(scheduler.events).isEmpty()
    }

    @Test
    fun `SaveSubscriptionUseCase cancels without scheduling when deadline is missing`() = runTest {
        val repo = FakeSubscriptionRepository()
        val prefs = FakeUserPreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val useCase = SaveSubscriptionUseCase(repo, prefs, scheduler, ValidateSubscriptionUseCase(), clock)

        useCase(
            Subscription(
                name = "Cloud Speicher",
                category = SubscriptionCategory.SOFTWARE,
                priceCents = 299L,
                billingInterval = BillingInterval.MONTHLY,
                cancellationDeadline = null,
            ),
        )

        assertThat(scheduler.events).containsExactly("CANCEL:1")
    }

    @Test
    fun `UpdateSubscriptionStatusUseCase cancels reminders on deactivation and reschedules on reactivation`() = runTest {
        val repo = FakeSubscriptionRepository()
        val prefs = FakeUserPreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val saveUseCase = SaveSubscriptionUseCase(repo, prefs, scheduler, ValidateSubscriptionUseCase(), clock)
        val statusUseCase = UpdateSubscriptionStatusUseCase(repo, prefs, scheduler, clock)

        val saved = (saveUseCase(
            Subscription(
                name = "Fitnessstudio",
                category = SubscriptionCategory.FITNESS,
                priceCents = 3490L,
                billingInterval = BillingInterval.MONTHLY,
                cancellationDeadline = LocalDate.of(2026, 9, 15),
            ),
        ) as SaveSubscriptionResult.Success).subscription
        scheduler.events.clear()

        // Kündigen -> nur stornieren, keine Neuplanung
        val cancelled = statusUseCase(saved.id, SubscriptionStatus.CANCELLED)
        assertThat(cancelled).isTrue()
        assertThat(repo.getById(saved.id)?.status).isEqualTo(SubscriptionStatus.CANCELLED)
        assertThat(scheduler.events).containsExactly("CANCEL:${saved.id}")

        scheduler.events.clear()

        // Reaktivieren -> zuerst stornieren, dann neu planen
        val reactivated = statusUseCase(saved.id, SubscriptionStatus.ACTIVE)
        assertThat(reactivated).isTrue()
        assertThat(scheduler.events).containsExactly(
            "CANCEL:${saved.id}",
            "SCHEDULE:${saved.id}@9:0",
        ).inOrder()

        // Unbekannte ID -> false
        assertThat(statusUseCase(999L, SubscriptionStatus.ARCHIVED)).isFalse()
    }

    @Test
    fun `DeleteSubscriptionUseCase cancels reminders before removing subscription`() = runTest {
        val repo = FakeSubscriptionRepository()
        val scheduler = FakeReminderScheduler()
        val id = repo.upsert(
            Subscription(
                name = "Zeitung",
                category = SubscriptionCategory.NEWS_MEDIA,
                priceCents = 1490L,
                billingInterval = BillingInterval.MONTHLY,
            ),
        )
        val deleteUseCase = DeleteSubscriptionUseCase(repo, scheduler)

        deleteUseCase(id)

        assertThat(scheduler.events).containsExactly("CANCEL:$id")
        assertThat(repo.getById(id)).isNull()
    }

    @Test
    fun `DeleteAllDataUseCase cancels all reminders, deletes subscriptions and resets preferences`() = runTest {
        val repo = FakeSubscriptionRepository()
        val prefs = FakeUserPreferencesRepository(
            UserPreferences(
                defaultReminderHour = 19,
                notificationPermissionPromptShown = true,
                themeMode = ThemeMode.DARK,
            ),
        )
        val scheduler = FakeReminderScheduler()
        val cacheCleaner = FakeUpdateCacheCleaner()
        repo.upsert(
            Subscription(
                name = "Streaming",
                category = SubscriptionCategory.STREAMING,
                priceCents = 999L,
                billingInterval = BillingInterval.MONTHLY,
            ),
        )
        val deleteAllUseCase = DeleteAllDataUseCase(repo, prefs, scheduler, cacheCleaner)

        deleteAllUseCase()

        assertThat(scheduler.events).containsExactly("CANCEL_ALL")
        assertThat(cacheCleaner.cleared).isTrue()
        assertThat(repo.items).isEmpty()
        assertThat(prefs.getPreferences()).isEqualTo(UserPreferences())
    }

    private class FakeSubscriptionRepository : SubscriptionRepository {
        private var nextId = 1L
        val items = LinkedHashMap<Long, Subscription>()
        private val flow = MutableStateFlow<List<Subscription>>(emptyList())

        override fun observeAll(): Flow<List<Subscription>> = flow
        override fun observeByStatus(status: SubscriptionStatus): Flow<List<Subscription>> =
            flow.map { list -> list.filter { it.status == status } }

        override fun observeActive(): Flow<List<Subscription>> =
            observeByStatus(SubscriptionStatus.ACTIVE)

        override fun observeById(id: Long): Flow<Subscription?> =
            flow.map { list -> list.firstOrNull { it.id == id } }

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

        override suspend fun updateStatus(id: Long, status: SubscriptionStatus, changedAt: Instant) {
            val existing = items[id] ?: return
            items[id] = existing.copy(
                status = status,
                updatedAt = changedAt,
                statusChangedAt = changedAt,
            )
            flow.value = items.values.toList()
        }

        override suspend fun deleteById(id: Long) {
            items.remove(id)
            flow.value = items.values.toList()
        }

        override suspend fun deleteAll() {
            items.clear()
            flow.value = emptyList()
        }
    }

    private class FakeUserPreferencesRepository(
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

    private class FakeUpdateCacheCleaner : UpdateCacheCleaner {
        var cleared: Boolean = false
        override suspend fun clearUpdateCache() {
            cleared = true
        }
    }

    private class FakeReminderScheduler : ReminderScheduler {
        val events = mutableListOf<String>()

        override suspend fun scheduleForSubscription(
            subscription: Subscription,
            defaultReminderHour: Int,
            defaultReminderMinute: Int,
        ) {
            events.add("SCHEDULE:${subscription.id}@$defaultReminderHour:$defaultReminderMinute")
        }

        override suspend fun cancelForSubscription(subscriptionId: Long) {
            events.add("CANCEL:$subscriptionId")
        }

        override suspend fun cancelAll() {
            events.add("CANCEL_ALL")
        }

        override suspend fun rescheduleAll(
            subscriptions: List<Subscription>,
            defaultReminderHour: Int,
            defaultReminderMinute: Int,
        ) {
            events.add("RESCHEDULE_ALL:${subscriptions.size}")
        }
    }
}
