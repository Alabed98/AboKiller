package de.abokiller.ui.detail

import de.abokiller.domain.model.DeadlineState
import de.abokiller.domain.model.NormalizedCost
import de.abokiller.domain.model.Subscription

data class SubscriptionDetailUiState(
    val isLoading: Boolean = true,
    val subscription: Subscription? = null,
    val deadlineState: DeadlineState = DeadlineState.Missing,
    val normalizedCost: NormalizedCost? = null,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val safeCancellationHost: String? = null,
    val notificationPermissionPromptShown: Boolean = false,
    val isTrialExpired: Boolean = false,
)
