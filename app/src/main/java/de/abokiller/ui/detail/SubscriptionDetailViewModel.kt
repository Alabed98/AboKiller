package de.abokiller.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.DeleteSubscriptionUseCase
import de.abokiller.domain.usecase.EvaluateDeadlineUseCase
import de.abokiller.domain.usecase.SaveSubscriptionResult
import de.abokiller.domain.usecase.SaveSubscriptionUseCase
import de.abokiller.domain.usecase.UpdateSubscriptionStatusUseCase
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import de.abokiller.ui.navigation.AboKillerRoutes
import de.abokiller.ui.navigation.SystemIntents
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Verwaltet den Zustand und alle Schnellaktionen (Statuswechsel, Probeabo-Umwandlung,
 * Kündigungsvorlage, Archivierung, Löschen) eines einzelnen Abonnements.
 */
@HiltViewModel
class SubscriptionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val calculateCostsUseCase: CalculateCostsUseCase,
    private val evaluateDeadlineUseCase: EvaluateDeadlineUseCase,
    private val updateSubscriptionStatusUseCase: UpdateSubscriptionStatusUseCase,
    private val saveSubscriptionUseCase: SaveSubscriptionUseCase,
    private val deleteSubscriptionUseCase: DeleteSubscriptionUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val subscriptionId: Long = savedStateHandle
        .get<Long>(AboKillerRoutes.ARG_SUBSCRIPTION_ID)
        ?: -1L

    val uiState: StateFlow<SubscriptionDetailUiState> = combine(
        subscriptionRepository.observeById(subscriptionId),
        userPreferencesRepository.observePreferences(),
    ) { subscription, prefs ->
        if (subscription == null) {
            SubscriptionDetailUiState(isLoading = false, subscription = null)
        } else {
            val today = LocalDate.now(clock)
            val isTrialExpired = subscription.isTrial &&
                subscription.status.isActiveForCostsAndReminders &&
                subscription.cancellationDeadline != null &&
                subscription.cancellationDeadline.isBefore(today)

            SubscriptionDetailUiState(
                isLoading = false,
                subscription = subscription,
                deadlineState = evaluateDeadlineUseCase(subscription),
                normalizedCost = calculateCostsUseCase.calculateForSubscription(subscription),
                reminderHour = subscription.reminderHour ?: prefs.defaultReminderHour,
                reminderMinute = subscription.reminderMinute ?: prefs.defaultReminderMinute,
                safeCancellationHost = SystemIntents.extractSafeHttpsHost(subscription.cancellationUrl),
                notificationPermissionPromptShown = prefs.notificationPermissionPromptShown,
                isTrialExpired = isTrialExpired,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SubscriptionDetailUiState(),
    )

    fun changeStatus(
        newStatus: SubscriptionStatus,
        onUpdated: (previousStatus: SubscriptionStatus, subscriptionName: String) -> Unit,
    ) {
        val current = uiState.value.subscription ?: return
        val previousStatus = current.status
        if (previousStatus == newStatus) return

        viewModelScope.launch {
            val updated = updateSubscriptionStatusUseCase(current.id, newStatus)
            if (updated) {
                onUpdated(previousStatus, current.name)
            }
        }
    }

    suspend fun restoreStatus(previousStatus: SubscriptionStatus) {
        if (subscriptionId > 0L) {
            updateSubscriptionStatusUseCase(subscriptionId, previousStatus)
        }
    }

    fun convertTrialToRegular(onConverted: (subscriptionName: String) -> Unit) {
        val current = uiState.value.subscription ?: return
        if (!current.isTrial || !current.status.isActiveForCostsAndReminders) return

        viewModelScope.launch {
            val result = saveSubscriptionUseCase(current.copy(isTrial = false))
            if (result is SaveSubscriptionResult.Success) {
                onConverted(current.name)
            }
        }
    }

    suspend fun restoreTrialState(wasTrial: Boolean) {
        val current = uiState.value.subscription ?: return
        if (current.isTrial == wasTrial) return
        saveSubscriptionUseCase(current.copy(isTrial = wasTrial))
    }

    fun updateCancellationDetails(
        recipientEmail: String?,
        customerNumber: String?,
    ) {
        val current = uiState.value.subscription ?: return
        val normalizedEmail = recipientEmail?.trim()?.ifEmpty { null }
        val normalizedCustomer = customerNumber?.trim()?.ifEmpty { null }
        if (normalizedEmail == current.cancellationEmail && normalizedCustomer == current.customerNumber) {
            return
        }

        viewModelScope.launch {
            saveSubscriptionUseCase(
                current.copy(
                    cancellationEmail = normalizedEmail,
                    customerNumber = normalizedCustomer,
                ),
            )
        }
    }

    fun isValidCancellationEmail(email: String): Boolean =
        ValidateSubscriptionUseCase.isValidCancellationEmail(email)

    fun deleteSubscription(onDeleted: (subscriptionName: String) -> Unit) {
        val current = uiState.value.subscription ?: return
        viewModelScope.launch {
            deleteSubscriptionUseCase(current.id)
            onDeleted(current.name)
        }
    }

    fun markNotificationPermissionPromptShown() {
        viewModelScope.launch {
            userPreferencesRepository.setNotificationPermissionPromptShown(true)
        }
    }
}
