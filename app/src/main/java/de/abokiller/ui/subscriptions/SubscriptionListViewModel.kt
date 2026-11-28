package de.abokiller.ui.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.EvaluateDeadlineUseCase
import de.abokiller.ui.navigation.SubscriptionTab
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Verwaltet Status-Filter (Aktiv / Pausiert / Archiv) und Sortierung der Abo-Liste.
 */
@HiltViewModel
class SubscriptionListViewModel @Inject constructor(
    subscriptionRepository: SubscriptionRepository,
    private val calculateCostsUseCase: CalculateCostsUseCase,
    private val evaluateDeadlineUseCase: EvaluateDeadlineUseCase,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(SubscriptionTab.ACTIVE)
    private val sortOrder = MutableStateFlow(SubscriptionSortOrder.DEADLINE)

    val uiState: StateFlow<SubscriptionListUiState> = combine(
        subscriptionRepository.observeAll(),
        selectedTab,
        sortOrder,
    ) { allSubscriptions, tab, sort ->
        val activeList = allSubscriptions.filter { it.status == SubscriptionStatus.ACTIVE }
        val pausedList = allSubscriptions.filter { it.status == SubscriptionStatus.PAUSED }
        val archiveList = allSubscriptions.filter { it.status in ARCHIVE_STATUSES }

        val filtered = when (tab) {
            SubscriptionTab.ACTIVE -> activeList
            SubscriptionTab.PAUSED -> pausedList
            SubscriptionTab.ARCHIVE -> archiveList
        }

        val rows = filtered.map { subscription ->
            SubscriptionListRow(
                subscription = subscription,
                deadlineState = evaluateDeadlineUseCase(subscription),
                normalizedCost = calculateCostsUseCase.calculateForSubscription(subscription),
            )
        }

        val sortedRows = sortRows(rows, sort)

        SubscriptionListUiState(
            isLoading = false,
            selectedTab = tab,
            sortOrder = sort,
            activeCount = activeList.size,
            pausedCount = pausedList.size,
            archiveCount = archiveList.size,
            items = sortedRows,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SubscriptionListUiState(),
    )

    fun selectTab(tab: SubscriptionTab) {
        selectedTab.value = tab
    }

    fun selectSortOrder(order: SubscriptionSortOrder) {
        sortOrder.value = order
    }

    private fun sortRows(
        rows: List<SubscriptionListRow>,
        order: SubscriptionSortOrder,
    ): List<SubscriptionListRow> = when (order) {
        SubscriptionSortOrder.DEADLINE -> rows.sortedWith(
            compareBy<SubscriptionListRow>(
                { row ->
                    val sub = row.subscription
                    when {
                        sub.cancellationDeadline != null -> 0
                        sub.isMonthlyCancellable && !sub.isTrial -> 1
                        else -> 2
                    }
                },
                { it.subscription.cancellationDeadline },
                { it.subscription.name.lowercase(Locale.GERMANY) },
            ),
        )

        SubscriptionSortOrder.COST_DESC -> rows.sortedWith(
            compareBy<SubscriptionListRow> { it.normalizedCost?.monthlyCents == null }
                .thenByDescending { it.normalizedCost?.monthlyCents ?: Long.MIN_VALUE }
                .thenByDescending { it.subscription.priceCents }
                .thenBy { it.subscription.name.lowercase(Locale.GERMANY) },
        )

        SubscriptionSortOrder.NAME_ASC -> rows.sortedBy {
            it.subscription.name.lowercase(Locale.GERMANY)
        }
    }

    companion object {
        val ARCHIVE_STATUSES: Set<SubscriptionStatus> = setOf(
            SubscriptionStatus.CANCELLED,
            SubscriptionStatus.ENDED,
            SubscriptionStatus.ARCHIVED,
        )
    }
}
