package de.abokiller.ui.subscriptions

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.abokiller.data.export.BackupImportMode
import de.abokiller.data.export.BackupImportResult
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.EvaluateDeadlineUseCase
import de.abokiller.ui.MainDispatcherRule
import de.abokiller.ui.navigation.SubscriptionTab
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

class SubscriptionListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-06-01T08:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `filters subscriptions by active, paused and archive tabs with accurate counts`() = runTest {
        val repo = InMemoryRepo(
            listOf(
                sub(1L, "Netflix", 1399L, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 7, 1)),
                sub(2L, "Fitness", 3990L, SubscriptionStatus.ACTIVE, null),
                sub(3L, "Zeitung", 990L, SubscriptionStatus.PAUSED, null),
                sub(4L, "Mobilfunk", 2499L, SubscriptionStatus.CANCELLED, null),
                sub(5L, "Cloud", 299L, SubscriptionStatus.ENDED, null),
                sub(6L, "Altvertrag", 500L, SubscriptionStatus.ARCHIVED, null),
            ),
        )
        val viewModel = SubscriptionListViewModel(
            subscriptionRepository = repo,
            calculateCostsUseCase = CalculateCostsUseCase(),
            evaluateDeadlineUseCase = EvaluateDeadlineUseCase(clock),
        )

        viewModel.uiState.test {
            val activeState = awaitItem()
            assertThat(activeState.activeCount).isEqualTo(2)
            assertThat(activeState.pausedCount).isEqualTo(1)
            assertThat(activeState.archiveCount).isEqualTo(3)
            assertThat(activeState.items.map { it.subscription.name })
                .containsExactly("Netflix", "Fitness")
                .inOrder()

            viewModel.selectTab(SubscriptionTab.PAUSED)
            val pausedState = awaitItem()
            assertThat(pausedState.items.map { it.subscription.name }).containsExactly("Zeitung")

            viewModel.selectTab(SubscriptionTab.ARCHIVE)
            val archiveState = awaitItem()
            assertThat(archiveState.items.map { it.subscription.name })
                .containsExactly("Altvertrag", "Cloud", "Mobilfunk")
                .inOrder()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sorts active subscriptions by deadline, monthly cost descending and name ascending`() = runTest {
        val repo = InMemoryRepo(
            listOf(
                sub(1L, "Zeta", 500L, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 6, 10)),
                sub(2L, "Alpha", 2500L, SubscriptionStatus.ACTIVE, null),
                sub(3L, "Beta", 12000L, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 8, 1), BillingInterval.YEARLY),
            ),
        )
        val viewModel = SubscriptionListViewModel(
            subscriptionRepository = repo,
            calculateCostsUseCase = CalculateCostsUseCase(),
            evaluateDeadlineUseCase = EvaluateDeadlineUseCase(clock),
        )

        viewModel.uiState.test {
            // Standard: DEADLINE (mit Datum zuerst, ohne Datum am Ende)
            val byDeadline = awaitItem()
            assertThat(byDeadline.items.map { it.subscription.name })
                .containsExactly("Zeta", "Beta", "Alpha")
                .inOrder()

            // COST_DESC: Alpha (25€/Mon), Beta (10€/Mon), Zeta (5€/Mon)
            viewModel.selectSortOrder(SubscriptionSortOrder.COST_DESC)
            val byCost = awaitItem()
            assertThat(byCost.items.map { it.subscription.name })
                .containsExactly("Alpha", "Beta", "Zeta")
                .inOrder()

            // NAME_ASC: Alpha, Beta, Zeta
            viewModel.selectSortOrder(SubscriptionSortOrder.NAME_ASC)
            val byName = awaitItem()
            assertThat(byName.items.map { it.subscription.name })
                .containsExactly("Alpha", "Beta", "Zeta")
                .inOrder()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deadline sort orders concrete deadlines first, then monthly-cancellable, then missing deadlines`() = runTest {
        val repo = InMemoryRepo(
            listOf(
                sub(1L, "Fehlt B", 1000L, SubscriptionStatus.ACTIVE, null),
                sub(2L, "Monatlich B", 1000L, SubscriptionStatus.ACTIVE, null, isMonthlyCancellable = true),
                sub(3L, "Frist Spät", 1000L, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 8, 1)),
                sub(4L, "Fehlt A", 1000L, SubscriptionStatus.ACTIVE, null),
                sub(5L, "Monatlich A", 1000L, SubscriptionStatus.ACTIVE, null, isMonthlyCancellable = true),
                sub(6L, "Frist Früh", 1000L, SubscriptionStatus.ACTIVE, LocalDate.of(2026, 6, 15)),
            ),
        )
        val viewModel = SubscriptionListViewModel(
            subscriptionRepository = repo,
            calculateCostsUseCase = CalculateCostsUseCase(),
            evaluateDeadlineUseCase = EvaluateDeadlineUseCase(clock),
        )

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.items.map { it.subscription.name })
                .containsExactly(
                    "Frist Früh",
                    "Frist Spät",
                    "Monatlich A",
                    "Monatlich B",
                    "Fehlt A",
                    "Fehlt B",
                )
                .inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun sub(
        id: Long,
        name: String,
        priceCents: Long,
        status: SubscriptionStatus,
        deadline: LocalDate?,
        interval: BillingInterval = BillingInterval.MONTHLY,
        isMonthlyCancellable: Boolean = false,
    ) = Subscription(
        id = id,
        name = name,
        category = SubscriptionCategory.STREAMING,
        priceCents = priceCents,
        billingInterval = interval,
        status = status,
        cancellationDeadline = deadline,
        isMonthlyCancellable = isMonthlyCancellable,
    )

    private class InMemoryRepo(initial: List<Subscription>) : SubscriptionRepository {
        private val flow = MutableStateFlow(initial)
        override fun observeAll(): Flow<List<Subscription>> = flow
        override fun observeByStatus(status: SubscriptionStatus): Flow<List<Subscription>> =
            flow.map { it.filter { s -> s.status == status } }

        override fun observeActive(): Flow<List<Subscription>> =
            observeByStatus(SubscriptionStatus.ACTIVE)

        override fun observeById(id: Long): Flow<Subscription?> =
            flow.map { it.firstOrNull { s -> s.id == id } }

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
        override suspend fun deleteAll() {}
    }
}
