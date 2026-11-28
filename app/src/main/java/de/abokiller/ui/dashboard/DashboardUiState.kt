package de.abokiller.ui.dashboard

import de.abokiller.domain.model.CostSummary
import de.abokiller.domain.model.DeadlineState
import de.abokiller.domain.model.Subscription
import de.abokiller.ui.navigation.SubscriptionTab
import de.abokiller.update.UpdateManifest
import de.abokiller.update.UpdateSheetState

data class DashboardDeadlineItem(
    val subscription: Subscription,
    val deadlineState: DeadlineState,
)

data class DashboardUiState(
    val isLoading: Boolean = true,
    val totalSubscriptionCount: Int = 0,
    val activeSubscriptionCount: Int = 0,
    val inactiveSubscriptionCount: Int = 0,
    val preferredInactiveTab: SubscriptionTab = SubscriptionTab.ARCHIVE,
    val hasActiveRemindersConfigured: Boolean = false,
    val notificationPermissionPromptShown: Boolean = false,
    val activeWithDeadlineCount: Int = 0,
    val missingDeadlineCount: Int = 0,
    val hasDeadlineWithin30Days: Boolean = false,
    val upcomingDeadlines: List<DashboardDeadlineItem> = emptyList(),
    val costSummary: CostSummary = CostSummary.EMPTY,
    val availableUpdateBanner: UpdateManifest? = null,
    val updateSheetState: UpdateSheetState? = null,
    val installedVersionName: String = "",
)
