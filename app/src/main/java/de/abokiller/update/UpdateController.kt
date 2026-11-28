package de.abokiller.update

import android.content.Context
import kotlinx.coroutines.flow.StateFlow

/**
 * UI-nahes Interface für den In-App-Updater, damit ViewModels ohne Android-Context
 * rein auf der JVM unit-testbar bleiben.
 */
interface UpdateController {
    val checkStatus: StateFlow<UpdateCheckStatus>
    val sheetState: StateFlow<UpdateSheetState?>
    val installedVersionName: String

    fun checkForUpdatesIfDue()
    fun checkForUpdatesManually()
    fun openUpdateSheet(manifest: UpdateManifest)
    fun dismissUpdateSheet()
    fun dismissBannerForCurrentUpdate()
    fun startDownloadAndVerify()
    fun cancelDownload()
    fun onResumeCheckInstallPermission(activityContext: Context)
    fun launchInstallIntent(launchContext: Context): Boolean
    fun openUnknownSourcesSettings(activityContext: Context)
}
