package de.abokiller.update

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/**
 * Reiner Kotlin-Parser und strenger Validator für `update.json` (0 Android-Imports,
 * vollständig auf der JVM ohne Zusatz-Dependencies testbar).
 */
object UpdateManifestParser {

    const val MAX_VERSION_NAME_LENGTH: Int = 50
    const val MAX_RELEASE_NOTES_LENGTH: Int = 2_000
    const val SHA256_HEX_LENGTH: Int = 64

    private const val GITHUB_HOST: String = "github.com"

    private val ALLOWED_CDN_REDIRECT_HOSTS: Set<String> = setOf(
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    fun buildManifestUrl(repoOwner: String, repoName: String): String =
        "https://github.com/$repoOwner/$repoName/releases/latest/download/update.json"

    fun isNewerVersion(manifest: UpdateManifest, installedVersionCode: Int): Boolean =
        manifest.versionCode > installedVersionCode

    fun parse(
        rawJson: String,
        repoOwner: String,
        repoName: String,
    ): UpdateManifest? {
        val cleanedJson = rawJson.removePrefix("\uFEFF")
        if (cleanedJson.isBlank()) return null

        val fields = try {
            SimpleJsonObjectParser(cleanedJson).parseTopLevelObject()
        } catch (_: IllegalArgumentException) {
            return null
        } ?: return null

        val versionCodeLong = fields["versionCode"] as? Long ?: return null
        if (versionCodeLong <= 0L || versionCodeLong > Int.MAX_VALUE.toLong()) return null
        val versionCode = versionCodeLong.toInt()

        val rawVersionName = fields["versionName"] as? String ?: return null
        if (rawVersionName.any { Character.isISOControl(it) }) return null
        val versionName = rawVersionName.trim()
        if (versionName.isEmpty() || versionName.length > MAX_VERSION_NAME_LENGTH) return null

        val rawApkUrl = fields["apkUrl"] as? String ?: return null
        if (!isAllowedUpdateUrl(rawApkUrl, repoOwner, repoName, isManifestRequest = false, isRedirect = false)) {
            return null
        }
        val apkUrl = rawApkUrl.trim()

        val rawSha256 = fields["sha256"] as? String ?: return null
        val sha256 = rawSha256.trim().lowercase(Locale.ROOT)
        if (!isValidSha256Hex(sha256)) return null

        val rawNotes = fields["releaseNotes"] as? String ?: ""
        val releaseNotes = sanitizeReleaseNotes(rawNotes)

        return UpdateManifest(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            sha256 = sha256,
            releaseNotes = releaseNotes,
        )
    }

    /**
     * Strenge URL-Allowlist ohne Wildcards:
     * - ausschließlich `https` auf Standardport (-1 oder 443), ohne UserInfo
     * - `rawAuthority` muss exakt `host` oder `host:443` entsprechen
     * - Hop 0 (`isRedirect = false`): ausschließlich `github.com`
     *   - Manifest (`isManifestRequest = true`): Pfad unter `/{repoOwner}/{repoName}/releases/`
     *   - APK (`isManifestRequest = false`): Pfad strikt unter `/{repoOwner}/{repoName}/releases/download/` mit Dateinamen
     * - Redirect-Hops (`isRedirect = true`): `github.com` (unter `/{repoOwner}/{repoName}/releases/`)
     *   oder GitHub-Asset-CDNs (`objects.githubusercontent.com`, `release-assets.githubusercontent.com`)
     *   mit nicht-leerem Pfad (`rawPath.length > 1`)
     */
    fun isAllowedUpdateUrl(
        rawUrl: String,
        repoOwner: String,
        repoName: String,
        isManifestRequest: Boolean,
        isRedirect: Boolean = false,
    ): Boolean {
        if (repoOwner.isBlank() || repoName.isBlank()) return false
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { Character.isISOControl(it) || it.isWhitespace() }) {
            return false
        }

        val uri = try {
            URI(trimmed)
        } catch (_: URISyntaxException) {
            return false
        }

        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null || uri.rawUserInfo != null) return false
        val rawAuthority = uri.rawAuthority ?: return false
        if (rawAuthority.contains('@')) return false

        val port = uri.port
        if (port != -1 && port != 443) return false

        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val lowerRawAuthority = rawAuthority.lowercase(Locale.ROOT)
        if (lowerRawAuthority != host && lowerRawAuthority != "$host:443") {
            return false
        }

        val isAllowedHost = if (isRedirect) {
            host == GITHUB_HOST || host in ALLOWED_CDN_REDIRECT_HOSTS
        } else {
            host == GITHUB_HOST
        }
        if (!isAllowedHost) return false

        val rawPath = uri.rawPath ?: return false
        val decodedPath = uri.path ?: return false
        val normalizedPath = uri.normalize().path ?: return false
        val lowerRawPath = rawPath.lowercase(Locale.ROOT)
        val lowerDecodedPath = decodedPath.lowercase(Locale.ROOT)
        val lowerNormalizedPath = normalizedPath.lowercase(Locale.ROOT)
        if (
            rawPath.contains("..") ||
            decodedPath.contains("..") ||
            normalizedPath.contains("..") ||
            decodedPath.contains('\\') ||
            lowerRawPath.contains("%2e") ||
            lowerRawPath.contains("%2f") ||
            lowerRawPath.contains("%5c")
        ) {
            return false
        }

        if (host == GITHUB_HOST) {
            val ownerLower = repoOwner.lowercase(Locale.ROOT)
            val repoLower = repoName.lowercase(Locale.ROOT)
            if (!isRedirect && !isManifestRequest) {
                val expectedDownloadPrefix = "/$ownerLower/$repoLower/releases/download/"
                if (
                    !lowerRawPath.startsWith(expectedDownloadPrefix) ||
                    !lowerDecodedPath.startsWith(expectedDownloadPrefix) ||
                    !lowerNormalizedPath.startsWith(expectedDownloadPrefix)
                ) {
                    return false
                }
                val remainderRaw = rawPath.substring(expectedDownloadPrefix.length)
                val remainderDecoded = decodedPath.substring(expectedDownloadPrefix.length)
                if (
                    remainderRaw.isEmpty() ||
                    remainderDecoded.isEmpty() ||
                    remainderRaw.endsWith('/') ||
                    remainderDecoded.endsWith('/') ||
                    remainderDecoded.substringAfterLast('/').isBlank()
                ) {
                    return false
                }
            } else {
                val expectedReleasesPrefix = "/$ownerLower/$repoLower/releases/"
                if (
                    !lowerRawPath.startsWith(expectedReleasesPrefix) ||
                    !lowerDecodedPath.startsWith(expectedReleasesPrefix) ||
                    !lowerNormalizedPath.startsWith(expectedReleasesPrefix)
                ) {
                    return false
                }
            }
        } else {
            // Redirect-Ziele auf GitHub-Asset-CDNs (Manifest und APK): Pfad darf nicht leer oder nur "/" sein.
            if (rawPath.length <= 1 || !rawPath.startsWith('/') || rawPath.all { it == '/' }) {
                return false
            }
        }

        return true
    }

    fun isValidSha256Hex(value: String): Boolean {
        if (value.length != SHA256_HEX_LENGTH) return false
        for (ch in value) {
            val isHex = ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'
            if (!isHex) return false
        }
        return true
    }

    private fun sanitizeReleaseNotes(raw: String): String {
        val normalized = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .filter { ch -> ch == '\n' || !Character.isISOControl(ch) }
            .trim()
        return if (normalized.length > MAX_RELEASE_NOTES_LENGTH) {
            normalized.substring(0, MAX_RELEASE_NOTES_LENGTH)
        } else {
            normalized
        }
    }

    /**
     * Minimalistischer, RFC-8259-konformer pure-Kotlin-Parser für flache JSON-Objekte.
     * Unbekannte verschachtelte Strukturen werden vorwärtskompatibel übersprungen.
     */
    private class SimpleJsonObjectParser(private val input: String) {
        private var pos: Int = 0

        fun parseTopLevelObject(): Map<String, Any?>? {
            skipWhitespace()
            if (peek() != '{') return null
            pos++
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                skipWhitespace()
                return if (pos == input.length) map else null
            }

            while (pos < input.length) {
                skipWhitespace()
                val key = readString() ?: return null
                skipWhitespace()
                if (peek() != ':') return null
                pos++
                skipWhitespace()
                val value = readValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        skipWhitespace()
                        return if (pos == input.length) map else null
                    }
                    else -> return null
                }
            }
            return null
        }

        private fun readValue(): Any? {
            val ch = peek() ?: throw IllegalArgumentException("Unerwartetes Ende")
            return when {
                ch == '"' -> readString() ?: throw IllegalArgumentException("Ungültiger String")
                ch == '-' || ch in '0'..'9' -> readNumber()
                ch == '{' -> {
                    skipNested('{', '}')
                    null
                }
                ch == '[' -> {
                    skipNested('[', ']')
                    null
                }
                input.startsWith("true", pos) -> {
                    pos += 4
                    true
                }
                input.startsWith("false", pos) -> {
                    pos += 5
                    false
                }
                input.startsWith("null", pos) -> {
                    pos += 4
                    null
                }
                else -> throw IllegalArgumentException("Ungültiger JSON-Wert")
            }
        }

        private fun readString(): String? {
            if (peek() != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) return null
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) return null
                                val hex = input.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> return null
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) return null
                        sb.append(ch)
                    }
                }
            }
            return null
        }

        private fun readNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            var isFloat = false
            while (pos < input.length) {
                val ch = input[pos]
                when {
                    ch in '0'..'9' -> pos++
                    ch == '.' || ch == 'e' || ch == 'E' || ch == '+' || ch == '-' -> {
                        isFloat = true
                        pos++
                    }
                    else -> break
                }
            }
            val token = input.substring(start, pos)
            return if (isFloat) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Ungültige Zahl")
            } else {
                token.toLongOrNull() ?: throw IllegalArgumentException("Ungültige Ganzzahl")
            }
        }

        private fun skipNested(open: Char, close: Char) {
            var depth = 0
            while (pos < input.length) {
                val ch = input[pos]
                when (ch) {
                    '"' -> readString() ?: throw IllegalArgumentException("Ungültiger String")
                    open -> {
                        depth++
                        pos++
                    }
                    close -> {
                        depth--
                        pos++
                        if (depth == 0) return
                    }
                    else -> pos++
                }
            }
            throw IllegalArgumentException("Unvollständige JSON-Struktur")
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos] in " \t\r\n") {
                pos++
            }
        }

        private fun peek(): Char? = if (pos < input.length) input[pos] else null
    }
}
