package de.abokiller.update

/**
 * Validiertes Update-Manifest aus `update.json` eines GitHub Releases.
 */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String = "",
)

/**
 * Zustand der Update-Prüfung (für Dashboard-Banner und Einstellungen).
 */
sealed interface UpdateCheckStatus {
    data object Idle : UpdateCheckStatus
    data object Checking : UpdateCheckStatus
    data class Available(val manifest: UpdateManifest) : UpdateCheckStatus
    data object UpToDate : UpdateCheckStatus
    data object Offline : UpdateCheckStatus
    data object NotConfigured : UpdateCheckStatus
    data object Error : UpdateCheckStatus
}

/**
 * Kategorisierte Fehlergründe im Update-Bottom-Sheet.
 */
enum class UpdateErrorReason {
    DOWNLOAD_FAILED,
    VERIFICATION_FAILED,
    INSTALLER_UNAVAILABLE,
}

/**
 * Zustand des interaktiven Update-Bottom-Sheets.
 */
sealed interface UpdateSheetState {
    data class Available(
        val manifest: UpdateManifest,
    ) : UpdateSheetState

    data class Downloading(
        val manifest: UpdateManifest,
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : UpdateSheetState

    data class Verifying(
        val manifest: UpdateManifest,
    ) : UpdateSheetState

    data class NeedsInstallPermission(
        val manifest: UpdateManifest,
        val apkFilePath: String,
    ) : UpdateSheetState

    data class ReadyToInstall(
        val manifest: UpdateManifest,
        val apkFilePath: String,
    ) : UpdateSheetState

    data class Error(
        val manifest: UpdateManifest,
        val reason: UpdateErrorReason,
        val apkFilePath: String? = null,
    ) : UpdateSheetState
}
