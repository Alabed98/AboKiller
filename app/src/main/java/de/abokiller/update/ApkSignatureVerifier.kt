package de.abokiller.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fail-closed Verifikation heruntergeladener APK-Archive gegen die aktuell installierte App:
 * 1. Exakter `packageName`-Abgleich (`applicationId`)
 * 2. Exakter `versionCode`-Abgleich gegen das Manifest (Downgrade-Schutz)
 * 3. Exakter SHA-256-Abgleich der Signatur-Zertifikate (API 26–35)
 */
@Singleton
class ApkSignatureVerifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun verify(apkFile: File, expectedVersionCode: Int): Boolean {
        if (!apkFile.isFile || expectedVersionCode <= 0) return false

        val packageManager = context.packageManager
        val archiveInfo = loadArchivePackageInfo(packageManager, apkFile) ?: return false
        val installedInfo = loadInstalledPackageInfo(packageManager, context.packageName) ?: return false

        if (archiveInfo.packageName != context.packageName) return false
        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val installedVersionCode = PackageInfoCompat.getLongVersionCode(installedInfo)
        if (archiveVersionCode != expectedVersionCode.toLong() || archiveVersionCode <= installedVersionCode) {
            return false
        }

        val archiveDigests = extractSigningDigests(archiveInfo)
        val installedDigests = extractSigningDigests(installedInfo)

        return archiveDigests.isNotEmpty() &&
            installedDigests.isNotEmpty() &&
            archiveDigests == installedDigests
    }

    private fun loadArchivePackageInfo(
        packageManager: PackageManager,
        apkFile: File,
    ): PackageInfo? = try {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_SIGNING_CERTIFICATES.toLong(),
                    ),
                )
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                @Suppress("DEPRECATION")
                packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                )
            }

            else -> {
                @Suppress("DEPRECATION")
                packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.GET_SIGNATURES,
                )
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun loadInstalledPackageInfo(
        packageManager: PackageManager,
        packageName: String,
    ): PackageInfo? = try {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_SIGNING_CERTIFICATES.toLong(),
                    ),
                )
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                )
            }

            else -> {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES,
                )
            }
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun extractSigningDigests(packageInfo: PackageInfo): Set<String> {
        val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures
        }

        if (signatures.isNullOrEmpty()) return emptySet()

        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.mapTo(LinkedHashSet(signatures.size)) { signature ->
            digest.reset()
            digest.digest(signature.toByteArray()).joinToString(separator = "") { byte ->
                "%02x".format(byte)
            }
        }
    }
}
