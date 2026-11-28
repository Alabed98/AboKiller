package de.abokiller.ui.subscriptions

import de.abokiller.domain.model.DeadlineState
import de.abokiller.domain.model.NormalizedCost
import de.abokiller.domain.model.Subscription
import de.abokiller.ui.navigation.SubscriptionTab

enum class SubscriptionSortOrder {
    DEADLINE,
    COST_DESC,
    NAME_ASC,
}

data class SubscriptionListRow(
    val subscription: Subscription,
    val deadlineState: DeadlineState,
    val normalizedCost: NormalizedCost?,
)

data class SubscriptionListUiState(
    val isLoading: Boolean = true,
    val selectedTab: SubscriptionTab = SubscriptionTab.ACTIVE,
    val sortOrder: SubscriptionSortOrder = SubscriptionSortOrder.DEADLINE,
    val activeCount: Int = 0,
    val pausedCount: Int = 0,
    val archiveCount: Int = 0,
    val items: List<SubscriptionListRow> = emptyList(),
)
