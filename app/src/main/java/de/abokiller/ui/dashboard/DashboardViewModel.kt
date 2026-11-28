package de.abokiller.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.abokiller.domain.model.DeadlineState
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.CalculateCostsUseCase
import de.abokiller.domain.usecase.EvaluateDeadlineUseCase
import de.abokiller.ui.navigation.SubscriptionTab
import de.abokiller.update.UpdateCheckStatus
import de.abokiller.update.UpdateController
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Bereitet die Dashboard-Ansicht reaktiv aus den gespeicherten Abonnements auf.
 * Inaktive Status (pausiert, gekündigt, beendet, archiviert) werden aus Kosten
 * und Fristen strikt ausgeschlossen und nur als ausblendbarer Hinweis gezählt.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val calculateCostsUseCase: CalculateCostsUseCase,
    private val evaluateDeadlineUseCase: EvaluateDeadlineUseCase,
    private val updateController: UpdateController,
) : ViewModel() {

    init {
        updateController.checkForUpdatesIfDue()
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        subscriptionRepository.observeAll(),
        userPreferencesRepository.observePreferences(),
        updateController.checkStatus,
        updateController.sheetState,
    ) { allSubscriptions, preferences, updateStatus, sheetState ->
        val active = allSubscriptions.filter { it.status == SubscriptionStatus.ACTIVE }
        val pausedCount = allSubscriptions.count { it.status == SubscriptionStatus.PAUSED }
        val archiveCount = allSubscriptions.count {
            it.status == SubscriptionStatus.CANCELLED ||
                it.status == SubscriptionStatus.ENDED ||
                it.status == SubscriptionStatus.ARCHIVED
        }
        val inactiveCount = pausedCount + archiveCount
        val preferredInactiveTab = if (archiveCount > 0) {
            SubscriptionTab.ARCHIVE
        } else {
            SubscriptionTab.PAUSED
        }

        val costSummary = calculateCostsUseCase(active)

        val activeWithDeadlines = active
            .filter { it.cancellationDeadline != null }
            .sortedWith(
                compareBy(
                    { it.cancellationDeadline },
                    { it.name.lowercase() },
                ),
            )
            .map { subscription ->
                DashboardDeadlineItem(
                    subscription = subscription,
                    deadlineState = evaluateDeadlineUseCase(subscription),
                )
            }

        val hasDeadlineWithin30Days = activeWithDeadlines.any { item ->
            item.deadlineState is DeadlineState.Overdue ||
                item.deadlineState is DeadlineState.DueToday ||
                item.deadlineState is DeadlineState.Urgent ||
                item.deadlineState is DeadlineState.Upcoming
        }

        val hasActiveRemindersConfigured = active.any {
            it.cancellationDeadline != null && it.reminderDaysBefore.isNotEmpty()
        }

        val missingDeadlineCount = active.count {
            it.cancellationDeadline == null && !(it.isMonthlyCancellable && !it.isTrial)
        }

        val availableManifest = (updateStatus as? UpdateCheckStatus.Available)
            ?.manifest
            ?.takeIf { it.versionCode > preferences.dismissedUpdateVersionCode }

        DashboardUiState(
            isLoading = false,
            totalSubscriptionCount = allSubscriptions.size,
            activeSubscriptionCount = active.size,
            inactiveSubscriptionCount = inactiveCount,
            preferredInactiveTab = preferredInactiveTab,
            hasActiveRemindersConfigured = hasActiveRemindersConfigured,
            notificationPermissionPromptShown = preferences.notificationPermissionPromptShown,
            activeWithDeadlineCount = activeWithDeadlines.size,
            missingDeadlineCount = missingDeadlineCount,
            hasDeadlineWithin30Days = hasDeadlineWithin30Days,
            upcomingDeadlines = activeWithDeadlines.take(MAX_UPCOMING_ITEMS),
            costSummary = costSummary,
            availableUpdateBanner = availableManifest,
            updateSheetState = sheetState,
            installedVersionName = updateController.installedVersionName,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState(
            installedVersionName = updateController.installedVersionName,
        ),
    )

    fun markNotificationPermissionPromptShown() {
        viewModelScope.launch {
            userPreferencesRepository.setNotificationPermissionPromptShown(true)
        }
    }

    fun openUpdateSheet() {
        val manifest = uiState.value.availableUpdateBanner ?: return
        updateController.openUpdateSheet(manifest)
    }

    fun dismissUpdateBanner() {
        updateController.dismissBannerForCurrentUpdate()
    }

    fun dismissUpdateSheet() {
        updateController.dismissUpdateSheet()
    }

    fun startUpdateDownload() {
        updateController.startDownloadAndVerify()
    }

    fun cancelUpdateDownload() {
        updateController.cancelDownload()
    }

    fun onResumeCheckInstallPermission(context: Context) {
        updateController.onResumeCheckInstallPermission(context)
    }

    fun launchUpdateInstall(context: Context) {
        updateController.launchInstallIntent(context)
    }

    fun openUnknownSourcesSettings(context: Context) {
        updateController.openUnknownSourcesSettings(context)
    }

    companion object {
        const val MAX_UPCOMING_ITEMS: Int = 3
    }
}
