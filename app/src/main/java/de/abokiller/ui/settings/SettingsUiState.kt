package de.abokiller.ui.settings

import de.abokiller.data.export.BackupError
import de.abokiller.data.export.BackupPayload
import de.abokiller.domain.model.UserPreferences
import de.abokiller.update.UpdateCheckStatus
import de.abokiller.update.UpdateSheetState

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val totalSubscriptionCount: Int = 0,
    val isDeletingAll: Boolean = false,
    val isBackupBusy: Boolean = false,
    val isCsvExportBusy: Boolean = false,
    val pendingRestorePayload: BackupPayload? = null,
    val backupImportError: BackupError? = null,
    val updateCheckStatus: UpdateCheckStatus = UpdateCheckStatus.Idle,
    val updateSheetState: UpdateSheetState? = null,
    val installedVersionName: String = "",
)
