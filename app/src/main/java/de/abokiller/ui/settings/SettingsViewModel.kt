package de.abokiller.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.abokiller.data.export.BackupError
import de.abokiller.data.export.BackupFileManager
import de.abokiller.data.export.BackupImportMode
import de.abokiller.data.export.BackupImportResult
import de.abokiller.data.export.BackupParseResult
import de.abokiller.data.export.BackupPayload
import de.abokiller.domain.model.ThemeMode
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.domain.usecase.DeleteAllDataUseCase
import de.abokiller.notifications.NotificationPublisher
import de.abokiller.update.UpdateCheckStatus
import de.abokiller.update.UpdateController
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Verwaltet App-Einstellungen (Darstellung, Benachrichtigungen inkl. Test-Erinnerung,
 * Bildschirmschutz, lokales JSON-Backup/-Restore, App-Updates und vollständige Datenlöschung).
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    subscriptionRepository: SubscriptionRepository,
    private val deleteAllDataUseCase: DeleteAllDataUseCase,
    private val updateController: UpdateController,
    private val backupFileManager: BackupFileManager,
    private val notificationPublisher: NotificationPublisher,
) : ViewModel() {

    private val isDeletingAll = MutableStateFlow(false)
    private val backupUiState = MutableStateFlow(BackupDialogState())

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            userPreferencesRepository.observePreferences(),
            subscriptionRepository.observeAll().map { it.size },
            isDeletingAll,
            backupUiState,
        ) { preferences, count, deleting, backup ->
            BaseSettingsState(preferences, count, deleting, backup)
        },
        updateController.checkStatus,
        updateController.sheetState,
    ) { base, updateStatus, sheetState ->
        SettingsUiState(
            preferences = base.preferences,
            totalSubscriptionCount = base.count,
            isDeletingAll = base.deleting,
            isBackupBusy = base.backup.isBusy,
            pendingRestorePayload = base.backup.pendingPayload,
            backupImportError = base.backup.importError,
            updateCheckStatus = updateStatus,
            updateSheetState = sheetState,
            installedVersionName = updateController.installedVersionName,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(
            installedVersionName = updateController.installedVersionName,
        ),
    )

    fun sendTestNotification(): Boolean = notificationPublisher.showTestReminder()

    fun buildSuggestedBackupFileName(): String = backupFileManager.buildSuggestedFileName()

    fun exportBackup(
        uri: Uri,
        onCompleted: (Result<Int>) -> Unit,
    ) {
        if (backupUiState.value.isBusy) return
        viewModelScope.launch {
            backupUiState.value = backupUiState.value.copy(isBusy = true)
            try {
                val result = backupFileManager.exportToUri(uri)
                onCompleted(result)
            } finally {
                backupUiState.value = backupUiState.value.copy(isBusy = false)
            }
        }
    }

    fun inspectBackupFile(uri: Uri) {
        if (backupUiState.value.isBusy) return
        viewModelScope.launch {
            backupUiState.value = BackupDialogState(isBusy = true)
            when (val parsed = backupFileManager.readAndValidateBackup(uri)) {
                is BackupParseResult.Success -> {
                    backupUiState.value = BackupDialogState(
                        isBusy = false,
                        pendingPayload = parsed.payload,
                    )
                }

                is BackupParseResult.Failure -> {
                    backupUiState.value = BackupDialogState(
                        isBusy = false,
                        importError = parsed.error,
                    )
                }
            }
        }
    }

    fun dismissRestoreDialog() {
        backupUiState.value = backupUiState.value.copy(pendingPayload = null)
    }

    fun dismissBackupErrorDialog() {
        backupUiState.value = backupUiState.value.copy(importError = null)
    }

    fun confirmImport(
        mode: BackupImportMode,
        onCompleted: (Result<BackupImportResult>) -> Unit,
    ) {
        val payload = backupUiState.value.pendingPayload ?: return
        if (backupUiState.value.isBusy) return

        viewModelScope.launch {
            backupUiState.value = BackupDialogState(isBusy = true)
            try {
                val result = runCatching {
                    backupFileManager.applyImport(payload = payload, mode = mode)
                }
                onCompleted(result)
            } finally {
                backupUiState.value = BackupDialogState(isBusy = false)
            }
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.updateThemeMode(themeMode)
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setDynamicColorEnabled(enabled)
        }
    }

    fun setScreenProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setScreenProtectionEnabled(enabled)
        }
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoUpdateCheckEnabled(enabled)
        }
    }

    fun checkForUpdatesManually() {
        updateController.checkForUpdatesManually()
    }

    fun openAvailableUpdateSheet() {
        val available = uiState.value.updateCheckStatus as? UpdateCheckStatus.Available ?: return
        updateController.openUpdateSheet(available.manifest)
    }

    fun dismissUpdateSheet() {
        updateController.dismissUpdateSheet()
    }

    fun dismissUpdateBanner() {
        updateController.dismissBannerForCurrentUpdate()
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

    fun markNotificationPermissionPromptShown() {
        viewModelScope.launch {
            userPreferencesRepository.setNotificationPermissionPromptShown(true)
        }
    }

    fun deleteAllData(onCompleted: () -> Unit) {
        if (isDeletingAll.value) return
        viewModelScope.launch {
            isDeletingAll.value = true
            try {
                deleteAllDataUseCase()
                onCompleted()
            } finally {
                isDeletingAll.value = false
            }
        }
    }

    private data class BackupDialogState(
        val isBusy: Boolean = false,
        val pendingPayload: BackupPayload? = null,
        val importError: BackupError? = null,
    )

    private data class BaseSettingsState(
        val preferences: de.abokiller.domain.model.UserPreferences,
        val count: Int,
        val deleting: Boolean,
        val backup: BackupDialogState,
    )
}
