package de.abokiller.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import de.abokiller.BuildConfig
import de.abokiller.di.IoDispatcher
import de.abokiller.domain.repository.UpdateCacheCleaner
import de.abokiller.domain.repository.UserPreferencesRepository
import de.abokiller.ui.navigation.SystemIntents
import java.io.File
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Zentrale Koordination für den sicheren In-App-Updater über GitHub Releases:
 * - Tägliche (24h) automatische oder manuelle Prüfung gegen `update.json`
 * - Download in `cacheDir/updates/`, SHA-256- & Signaturprüfung vor Installation
 * - Automatische Fortsetzung nach Erteilen von `REQUEST_INSTALL_PACKAGES`
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val gitHubUpdateClient: GitHubUpdateClient,
    private val apkSignatureVerifier: ApkSignatureVerifier,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UpdateCacheCleaner, UpdateController {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _checkStatus = MutableStateFlow<UpdateCheckStatus>(UpdateCheckStatus.Idle)
    override val checkStatus: StateFlow<UpdateCheckStatus> = _checkStatus.asStateFlow()

    private val _sheetState = MutableStateFlow<UpdateSheetState?>(null)
    override val sheetState: StateFlow<UpdateSheetState?> = _sheetState.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    override val installedVersionName: String
        get() = BuildConfig.VERSION_NAME

    val installedVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    private val repoOwner: String
        get() = BuildConfig.UPDATE_REPO_OWNER.trim()

    private val repoName: String
        get() = BuildConfig.UPDATE_REPO_NAME.trim()

    private fun isRepoConfigured(): Boolean =
        repoOwner.isNotEmpty() && repoName.isNotEmpty()

    private fun updatesDir(): File = File(context.cacheDir, UPDATES_DIR_NAME)

    override fun checkForUpdatesIfDue() {
        if (!isRepoConfigured()) return
        if (checkJob?.isActive == true) return

        checkJob = scope.launch {
            val prefs = userPreferencesRepository.getPreferences()
            if (!prefs.autoUpdateCheckEnabled) return@launch

            val nowMillis = clock.instant().toEpochMilli()
            if (nowMillis - prefs.lastUpdateCheckEpochMillis < AUTO_CHECK_INTERVAL_MILLIS) {
                return@launch
            }

            when (val result = gitHubUpdateClient.fetchManifest(repoOwner, repoName)) {
                is ManifestFetchResult.Success -> {
                    userPreferencesRepository.setLastUpdateCheckEpochMillis(nowMillis)
                    val manifest = result.manifest
                    if (UpdateManifestParser.isNewerVersion(manifest, installedVersionCode)) {
                        _checkStatus.value = UpdateCheckStatus.Available(manifest)
                    } else {
                        _checkStatus.value = UpdateCheckStatus.UpToDate
                    }
                }

                ManifestFetchResult.NotFound -> {
                    userPreferencesRepository.setLastUpdateCheckEpochMillis(nowMillis)
                    _checkStatus.value = UpdateCheckStatus.UpToDate
                }

                // Bei automatischem Check bleiben Offline-/Fehlerzustände still.
                ManifestFetchResult.Offline,
                ManifestFetchResult.InvalidOrError -> Unit
            }
        }
    }

    override fun checkForUpdatesManually() {
        if (!isRepoConfigured()) {
            _checkStatus.value = UpdateCheckStatus.NotConfigured
            return
        }
        if (checkJob?.isActive == true) return

        checkJob = scope.launch {
            _checkStatus.value = UpdateCheckStatus.Checking
            val nowMillis = clock.instant().toEpochMilli()

            when (val result = gitHubUpdateClient.fetchManifest(repoOwner, repoName)) {
                is ManifestFetchResult.Success -> {
                    userPreferencesRepository.setLastUpdateCheckEpochMillis(nowMillis)
                    val manifest = result.manifest
                    _checkStatus.value = if (
                        UpdateManifestParser.isNewerVersion(manifest, installedVersionCode)
                    ) {
                        UpdateCheckStatus.Available(manifest)
                    } else {
                        UpdateCheckStatus.UpToDate
                    }
                }

                ManifestFetchResult.NotFound -> {
                    userPreferencesRepository.setLastUpdateCheckEpochMillis(nowMillis)
                    _checkStatus.value = UpdateCheckStatus.UpToDate
                }

                ManifestFetchResult.Offline -> {
                    _checkStatus.value = UpdateCheckStatus.Offline
                }

                ManifestFetchResult.InvalidOrError -> {
                    _checkStatus.value = UpdateCheckStatus.Error
                }
            }
        }
    }

    override fun openUpdateSheet(manifest: UpdateManifest) {
        val current = _sheetState.value
        if (current != null) return
        _sheetState.value = UpdateSheetState.Available(manifest)
    }

    override fun dismissUpdateSheet() {
        if (_sheetState.value is UpdateSheetState.Downloading ||
            _sheetState.value is UpdateSheetState.Verifying
        ) {
            cancelDownload()
            return
        }
        _sheetState.value = null
    }

    override fun dismissBannerForCurrentUpdate() {
        val available = _checkStatus.value as? UpdateCheckStatus.Available ?: return
        scope.launch {
            userPreferencesRepository.setDismissedUpdateVersionCode(available.manifest.versionCode)
        }
    }

    override fun startDownloadAndVerify() {
        val manifest = currentSheetManifest() ?: return
        if (downloadJob?.isActive == true) return

        downloadJob = scope.launch {
            try {
                val dir = updatesDir()
                deleteAllFilesIn(dir)

                _sheetState.value = UpdateSheetState.Downloading(
                    manifest = manifest,
                    downloadedBytes = 0L,
                    totalBytes = null,
                )

                val downloadResult = gitHubUpdateClient.downloadApkAndVerifySha256(
                    apkUrl = manifest.apkUrl,
                    expectedSha256Hex = manifest.sha256,
                    repoOwner = repoOwner,
                    repoName = repoName,
                    updatesDir = dir,
                    onProgress = { downloaded, total ->
                        _sheetState.value = UpdateSheetState.Downloading(
                            manifest = manifest,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                        )
                    },
                )

                when (downloadResult) {
                    ApkDownloadResult.DownloadFailed -> {
                        _sheetState.value = UpdateSheetState.Error(
                            manifest = manifest,
                            reason = UpdateErrorReason.DOWNLOAD_FAILED,
                        )
                        return@launch
                    }

                    ApkDownloadResult.ChecksumMismatch -> {
                        _sheetState.value = UpdateSheetState.Error(
                            manifest = manifest,
                            reason = UpdateErrorReason.VERIFICATION_FAILED,
                        )
                        return@launch
                    }

                    is ApkDownloadResult.Success -> {
                        _sheetState.value = UpdateSheetState.Verifying(manifest)
                        val partFile = downloadResult.partFile
                        val signatureValid = apkSignatureVerifier.verify(
                            apkFile = partFile,
                            expectedVersionCode = manifest.versionCode,
                        )
                        if (!signatureValid) {
                            partFile.delete()
                            _sheetState.value = UpdateSheetState.Error(
                                manifest = manifest,
                                reason = UpdateErrorReason.VERIFICATION_FAILED,
                            )
                            return@launch
                        }

                        val targetFile = File(dir, "$APK_FILE_PREFIX${manifest.versionCode}$APK_FILE_SUFFIX")
                        if (targetFile.exists()) {
                            targetFile.delete()
                        }
                        val moved = partFile.renameTo(targetFile) || runCatching {
                            partFile.copyTo(targetFile, overwrite = true)
                            partFile.delete()
                            true
                        }.getOrDefault(false)

                        if (!moved || !targetFile.isFile) {
                            partFile.delete()
                            targetFile.delete()
                            _sheetState.value = UpdateSheetState.Error(
                                manifest = manifest,
                                reason = UpdateErrorReason.DOWNLOAD_FAILED,
                            )
                            return@launch
                        }

                        if (context.packageManager.canRequestPackageInstalls()) {
                            _sheetState.value = UpdateSheetState.ReadyToInstall(
                                manifest = manifest,
                                apkFilePath = targetFile.absolutePath,
                            )
                            launchInstallIntent(context)
                        } else {
                            _sheetState.value = UpdateSheetState.NeedsInstallPermission(
                                manifest = manifest,
                                apkFilePath = targetFile.absolutePath,
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                File(updatesDir(), GitHubUpdateClient.PART_FILE_NAME).delete()
                throw cancelled
            }
        }
    }

    override fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _sheetState.value = null
        scope.launch {
            deleteAllFilesIn(updatesDir())
        }
    }

    override fun onResumeCheckInstallPermission(activityContext: Context) {
        val current = _sheetState.value as? UpdateSheetState.NeedsInstallPermission ?: return
        if (!activityContext.packageManager.canRequestPackageInstalls()) return

        val apkFile = File(current.apkFilePath)
        if (!apkFile.isFile) {
            _sheetState.value = UpdateSheetState.Available(current.manifest)
            return
        }

        _sheetState.value = UpdateSheetState.ReadyToInstall(
            manifest = current.manifest,
            apkFilePath = current.apkFilePath,
        )
        launchInstallIntent(activityContext)
    }

    override fun launchInstallIntent(launchContext: Context): Boolean {
        val current = _sheetState.value ?: return false
        val (manifest, apkPath) = when (current) {
            is UpdateSheetState.ReadyToInstall -> current.manifest to current.apkFilePath
            is UpdateSheetState.NeedsInstallPermission -> current.manifest to current.apkFilePath
            is UpdateSheetState.Error -> {
                val path = current.apkFilePath ?: return false
                current.manifest to path
            }
            else -> return false
        }

        val apkFile = File(apkPath)
        val canonicalDir = runCatching { updatesDir().canonicalPath }.getOrNull() ?: return false
        val canonicalFile = runCatching { apkFile.canonicalPath }.getOrNull() ?: return false
        if (!apkFile.isFile || !canonicalFile.startsWith("$canonicalDir${File.separator}")) {
            _sheetState.value = UpdateSheetState.Error(
                manifest = manifest,
                reason = UpdateErrorReason.DOWNLOAD_FAILED,
            )
            return false
        }

        val contentUri = try {
            FileProvider.getUriForFile(
                launchContext,
                "${launchContext.packageName}.fileprovider",
                apkFile,
            )
        } catch (_: IllegalArgumentException) {
            _sheetState.value = UpdateSheetState.Error(
                manifest = manifest,
                reason = UpdateErrorReason.INSTALLER_UNAVAILABLE,
                apkFilePath = apkPath,
            )
            return false
        }

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            launchContext.startActivity(installIntent)
            true
        } catch (_: ActivityNotFoundException) {
            _sheetState.value = UpdateSheetState.Error(
                manifest = manifest,
                reason = UpdateErrorReason.INSTALLER_UNAVAILABLE,
                apkFilePath = apkPath,
            )
            false
        }
    }

    override fun openUnknownSourcesSettings(activityContext: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${activityContext.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            activityContext.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            SystemIntents.openAppDetailsSettings(activityContext)
        }
    }

    /**
     * Bereinigt beim App-Start veraltete `.part`-Dateien und bereits installierte APK-Archive.
     */
    fun cleanupStaleUpdates() {
        scope.launch {
            val dir = updatesDir()
            if (!dir.isDirectory) return@launch
            val nowMillis = clock.instant().toEpochMilli()
            dir.listFiles()?.forEach { file ->
                val isPart = file.name == GitHubUpdateClient.PART_FILE_NAME
                val isOutdatedApk = file.name.startsWith(APK_FILE_PREFIX) &&
                    file.name.endsWith(APK_FILE_SUFFIX) &&
                    (
                        file.name
                            .removePrefix(APK_FILE_PREFIX)
                            .removeSuffix(APK_FILE_SUFFIX)
                            .toIntOrNull()
                            ?.let { it <= installedVersionCode }
                            ?: true
                        )
                val isExpired = nowMillis - file.lastModified() > STALE_FILE_MAX_AGE_MILLIS
                if (isPart || isOutdatedApk || isExpired) {
                    file.delete()
                }
            }
        }
    }

    override suspend fun clearUpdateCache() {
        downloadJob?.cancel()
        downloadJob = null
        _sheetState.value = null
        _checkStatus.value = UpdateCheckStatus.Idle
        withContext(ioDispatcher) {
            deleteAllFilesIn(updatesDir())
        }
    }

    private fun currentSheetManifest(): UpdateManifest? = when (val state = _sheetState.value) {
        is UpdateSheetState.Available -> state.manifest
        is UpdateSheetState.Downloading -> state.manifest
        is UpdateSheetState.Verifying -> state.manifest
        is UpdateSheetState.NeedsInstallPermission -> state.manifest
        is UpdateSheetState.ReadyToInstall -> state.manifest
        is UpdateSheetState.Error -> state.manifest
        null -> null
    }

    private fun deleteAllFilesIn(dir: File) {
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            file.deleteRecursively()
        }
    }

    companion object {
        const val UPDATES_DIR_NAME: String = "updates"
        private const val APK_FILE_PREFIX: String = "abocheck-update-"
        private const val APK_FILE_SUFFIX: String = ".apk"
        private const val APK_MIME_TYPE: String = "application/vnd.android.package-archive"
        private const val AUTO_CHECK_INTERVAL_MILLIS: Long = 24L * 60L * 60L * 1_000L
        private const val STALE_FILE_MAX_AGE_MILLIS: Long = 7L * 24L * 60L * 60L * 1_000L
    }
}
