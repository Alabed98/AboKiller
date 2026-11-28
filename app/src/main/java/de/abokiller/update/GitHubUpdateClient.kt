package de.abokiller.update

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

sealed interface ManifestFetchResult {
    data class Success(val manifest: UpdateManifest) : ManifestFetchResult
    data object NotFound : ManifestFetchResult
    data object Offline : ManifestFetchResult
    data object InvalidOrError : ManifestFetchResult
}

sealed interface ApkDownloadResult {
    data class Success(val partFile: File) : ApkDownloadResult
    data object ChecksumMismatch : ApkDownloadResult
    data object DownloadFailed : ApkDownloadResult
}

/**
 * Gehärteter HTTPS-Client für GitHub Releases auf Basis von [HttpsURLConnection]
 * ohne Fremd-SDKs: manuelle Redirect-Prüfung gegen die Host-Allowlist, harte Byte-Limits
 * und On-the-fly-SHA-256-Prüfung.
 */
@Singleton
class GitHubUpdateClient @Inject constructor() {

    suspend fun fetchManifest(
        repoOwner: String,
        repoName: String,
    ): ManifestFetchResult {
        val manifestUrl = UpdateManifestParser.buildManifestUrl(repoOwner, repoName)
        var connection: HttpsURLConnection? = null
        return try {
            val opened = openValidatedConnection(
                initialUrl = manifestUrl,
                repoOwner = repoOwner,
                repoName = repoName,
                isManifestRequest = true,
                readTimeoutMs = MANIFEST_READ_TIMEOUT_MS,
            ) ?: return ManifestFetchResult.InvalidOrError
            connection = opened

            when (opened.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val bytes = readBoundedBytes(opened, MAX_MANIFEST_BYTES)
                        ?: return ManifestFetchResult.InvalidOrError
                    val rawJson = String(bytes, StandardCharsets.UTF_8)
                    val parsed = UpdateManifestParser.parse(rawJson, repoOwner, repoName)
                        ?: return ManifestFetchResult.InvalidOrError
                    ManifestFetchResult.Success(parsed)
                }

                HttpURLConnection.HTTP_NOT_FOUND -> ManifestFetchResult.NotFound
                else -> ManifestFetchResult.InvalidOrError
            }
        } catch (_: UnknownHostException) {
            ManifestFetchResult.Offline
        } catch (_: ConnectException) {
            ManifestFetchResult.Offline
        } catch (_: NoRouteToHostException) {
            ManifestFetchResult.Offline
        } catch (_: SocketTimeoutException) {
            ManifestFetchResult.Offline
        } catch (_: IOException) {
            ManifestFetchResult.InvalidOrError
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApkAndVerifySha256(
        apkUrl: String,
        expectedSha256Hex: String,
        repoOwner: String,
        repoName: String,
        updatesDir: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): ApkDownloadResult {
        val expectedHashBytes = hexToBytes(expectedSha256Hex)
            ?: return ApkDownloadResult.ChecksumMismatch

        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            return ApkDownloadResult.DownloadFailed
        }
        if (updatesDir.usableSpace < MIN_FREE_SPACE_BYTES) {
            return ApkDownloadResult.DownloadFailed
        }

        val partFile = File(updatesDir, PART_FILE_NAME)
        if (partFile.exists()) {
            partFile.delete()
        }

        var connection: HttpsURLConnection? = null
        var success = false
        try {
            val opened = openValidatedConnection(
                initialUrl = apkUrl,
                repoOwner = repoOwner,
                repoName = repoName,
                isManifestRequest = false,
                readTimeoutMs = APK_READ_TIMEOUT_MS,
            ) ?: return ApkDownloadResult.DownloadFailed
            connection = opened

            if (opened.responseCode != HttpURLConnection.HTTP_OK) {
                return ApkDownloadResult.DownloadFailed
            }

            val contentLength = opened.contentLengthLong.takeIf { it > 0L }
            if (contentLength != null) {
                if (contentLength > MAX_APK_BYTES) {
                    return ApkDownloadResult.DownloadFailed
                }
                if (updatesDir.usableSpace < contentLength + SPACE_BUFFER_BYTES) {
                    return ApkDownloadResult.DownloadFailed
                }
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var totalRead = 0L
            var lastReportedBytes = 0L

            opened.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break

                        totalRead += read
                        if (totalRead > MAX_APK_BYTES) {
                            return ApkDownloadResult.DownloadFailed
                        }

                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)

                        if (totalRead - lastReportedBytes >= PROGRESS_REPORT_STEP_BYTES) {
                            lastReportedBytes = totalRead
                            onProgress(totalRead, contentLength)
                        }
                    }
                    output.fd.sync()
                }
            }

            if (totalRead <= 0L) {
                return ApkDownloadResult.DownloadFailed
            }
            onProgress(totalRead, contentLength)

            val actualHashBytes = digest.digest()
            if (!MessageDigest.isEqual(actualHashBytes, expectedHashBytes)) {
                return ApkDownloadResult.ChecksumMismatch
            }

            success = true
            return ApkDownloadResult.Success(partFile)
        } catch (_: IOException) {
            return ApkDownloadResult.DownloadFailed
        } finally {
            connection?.disconnect()
            if (!success && partFile.exists()) {
                partFile.delete()
            }
        }
    }

    private suspend fun openValidatedConnection(
        initialUrl: String,
        repoOwner: String,
        repoName: String,
        isManifestRequest: Boolean,
        readTimeoutMs: Int,
    ): HttpsURLConnection? {
        var currentUrlString = initialUrl.trim()
        for (hop in 0..MAX_REDIRECTS) {
            coroutineContext.ensureActive()
            if (!UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = currentUrlString,
                    repoOwner = repoOwner,
                    repoName = repoName,
                    isManifestRequest = isManifestRequest,
                    isRedirect = hop > 0,
                )
            ) {
                return null
            }

            val expectedUri = try {
                URI(currentUrlString)
            } catch (_: URISyntaxException) {
                return null
            }

            val url = try {
                URL(currentUrlString)
            } catch (_: MalformedURLException) {
                return null
            }

            if (
                !url.protocol.equals("https", ignoreCase = true) ||
                expectedUri.host.isNullOrEmpty() ||
                !url.host.equals(expectedUri.host, ignoreCase = true)
            ) {
                return null
            }

            val connection = (url.openConnection() as? HttpsURLConnection) ?: return null
            var handOffConnection = false
            try {
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = readTimeoutMs
                connection.requestMethod = "GET"
                connection.setRequestProperty("User-Agent", USER_AGENT)
                connection.setRequestProperty("Cache-Control", "no-cache")

                val status = connection.responseCode
                if (status in REDIRECT_STATUS_CODES) {
                    val location = connection.getHeaderField("Location")
                    if (location.isNullOrBlank() || hop == MAX_REDIRECTS) {
                        return null
                    }
                    val resolved = try {
                        url.toURI().resolve(location).toASCIIString()
                    } catch (_: IllegalArgumentException) {
                        return null
                    } catch (_: URISyntaxException) {
                        return null
                    }
                    currentUrlString = resolved.trim()
                    continue
                }

                handOffConnection = true
                return connection
            } finally {
                if (!handOffConnection) {
                    connection.disconnect()
                }
            }
        }
        return null
    }

    private suspend fun readBoundedBytes(
        connection: HttpsURLConnection,
        maxBytes: Int,
    ): ByteArray? {
        val contentLength = connection.contentLengthLong
        if (contentLength > maxBytes.toLong()) return null

        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4_096)
        connection.inputStream.use { input ->
            while (true) {
                coroutineContext.ensureActive()
                val read = input.read(buffer)
                if (read == -1) break
                if (output.size() + read > maxBytes) return null
                output.write(buffer, 0, read)
            }
        }
        return output.toByteArray()
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (!UpdateManifestParser.isValidSha256Hex(hex)) return null
        val result = ByteArray(hex.length / 2)
        for (i in result.indices) {
            val high = Character.digit(hex[i * 2], 16)
            val low = Character.digit(hex[i * 2 + 1], 16)
            if (high < 0 || low < 0) return null
            result[i] = ((high shl 4) or low).toByte()
        }
        return result
    }

    companion object {
        const val USER_AGENT: String = "AboCheck-Updater"
        const val CONNECT_TIMEOUT_MS: Int = 10_000
        const val MANIFEST_READ_TIMEOUT_MS: Int = 15_000
        const val APK_READ_TIMEOUT_MS: Int = 30_000
        const val MAX_REDIRECTS: Int = 5
        const val MAX_MANIFEST_BYTES: Int = 65_536
        const val MAX_APK_BYTES: Long = 104_857_600L
        const val MIN_FREE_SPACE_BYTES: Long = 20L * 1024L * 1024L
        const val SPACE_BUFFER_BYTES: Long = 10L * 1024L * 1024L
        const val PART_FILE_NAME: String = "download.part"
        private const val STREAM_BUFFER_SIZE: Int = 16_384
        private const val PROGRESS_REPORT_STEP_BYTES: Long = 65_536L

        private val REDIRECT_STATUS_CODES: Set<Int> = setOf(301, 302, 303, 307, 308)
    }
}
