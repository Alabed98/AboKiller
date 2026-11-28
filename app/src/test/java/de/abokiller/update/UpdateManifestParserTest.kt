package de.abokiller.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdateManifestParserTest {

    private val owner = "Alabed98"
    private val repo = "AboKiller"
    private val validSha = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"

    @Test
    fun `parses valid update manifest and ignores unknown forward-compatible fields`() {
        val json = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "apkUrl": "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/abocheck-1.1.0.apk",
              "sha256": "${validSha.uppercase()}",
              "releaseNotes": "- Monatlich kündbar\n- Fehlerbehebungen",
              "extraFutureObject": { "nested": [1, 2, 3] }
            }
        """.trimIndent()

        val manifest = UpdateManifestParser.parse(json, owner, repo)

        assertThat(manifest).isNotNull()
        assertThat(manifest?.versionCode).isEqualTo(2)
        assertThat(manifest?.versionName).isEqualTo("1.1.0")
        assertThat(manifest?.sha256).isEqualTo(validSha)
        assertThat(manifest?.releaseNotes).isEqualTo("- Monatlich kündbar\n- Fehlerbehebungen")
        assertThat(UpdateManifestParser.isNewerVersion(requireNotNull(manifest), 1)).isTrue()
        assertThat(UpdateManifestParser.isNewerVersion(manifest, 2)).isFalse()
        assertThat(UpdateManifestParser.isNewerVersion(manifest, 3)).isFalse()
    }

    @Test
    fun `rejects invalid sha256 hashes and non-positive versionCode`() {
        val badShaJson = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "apkUrl": "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/app.apk",
              "sha256": "zzzz_not_a_valid_sha256"
            }
        """.trimIndent()
        assertThat(UpdateManifestParser.parse(badShaJson, owner, repo)).isNull()

        val shortShaJson = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "apkUrl": "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/app.apk",
              "sha256": "abcdef"
            }
        """.trimIndent()
        assertThat(UpdateManifestParser.parse(shortShaJson, owner, repo)).isNull()

        val zeroVersionJson = """
            {
              "versionCode": 0,
              "versionName": "1.1.0",
              "apkUrl": "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/app.apk",
              "sha256": "$validSha"
            }
        """.trimIndent()
        assertThat(UpdateManifestParser.parse(zeroVersionJson, owner, repo)).isNull()
    }

    @Test
    fun `strips control chars except newlines from releaseNotes and truncates at 2000 chars`() {
        val overlongNotes = "Zeile 1\\r\\nZeile 2\\u0007\\u0000 " + "x".repeat(2500)
        val json = """
            {
              "versionCode": 3,
              "versionName": "1.2.0",
              "apkUrl": "https://github.com/Alabed98/AboKiller/releases/download/v1.2.0/app.apk",
              "sha256": "$validSha",
              "releaseNotes": "$overlongNotes"
            }
        """.trimIndent()

        val manifest = UpdateManifestParser.parse(json, owner, repo)

        assertThat(manifest).isNotNull()
        assertThat(manifest?.releaseNotes?.length).isEqualTo(UpdateManifestParser.MAX_RELEASE_NOTES_LENGTH)
        assertThat(manifest?.releaseNotes).startsWith("Zeile 1\nZeile 2 ")
        assertThat(manifest?.releaseNotes?.contains('\u0007')).isFalse()
        assertThat(manifest?.releaseNotes?.contains('\u0000')).isFalse()
        assertThat(manifest?.releaseNotes?.contains('\r')).isFalse()
    }

    @Test
    fun `enforces strict host, scheme, repo path, port and userinfo allowlist on hop 0`() {
        val allowedApkHop0Urls = listOf(
            "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com:443/alabed98/abokiller/releases/download/v1.1.0/abocheck.apk",
            "https://GITHUB.COM:443/Alabed98/AboKiller/releases/download/AboCheck-1.1.0.apk",
        )
        for (url in allowedApkHop0Urls) {
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = false,
                ),
            ).isTrue()
        }

        val allowedManifestHop0Urls = listOf(
            "https://github.com/Alabed98/AboKiller/releases/latest/download/update.json",
            "https://github.com:443/alabed98/abokiller/releases/download/v1.1.0/update.json",
        )
        for (url in allowedManifestHop0Urls) {
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = true,
                    isRedirect = false,
                ),
            ).isTrue()
        }

        val blockedUrls = listOf(
            "http://github.com/Alabed98/AboKiller/releases/download/v1.1.0/app.apk",
            "https://github.com/otherUser/AboKiller/releases/download/v1.1.0/app.apk",
            "https://github.com/Alabed98/OtherRepo/releases/download/v1.1.0/app.apk",
            "https://github.com/Alabed98/AboKiller/blob/main/app.apk",
            "https://github.com/Alabed98/AboKiller/releases/../raw/app.apk",
            "https://github.com/Alabed98/AboKiller/releases/%2e%2e/%2e%2e/other/repo/releases/download/v1/x.apk",
            "https://github.com/Alabed98/AboKiller/releases/%2E%2E/blob/main/x.apk",
            "https://github.com/Alabed98/AboKiller/releases/download%2f..%2fx.apk",
            "https://evil-github.com/Alabed98/AboKiller/releases/download/v1.1.0/app.apk",
            "https://objects.githubusercontent.com.evil.tld/file.apk",
            "https://user@github.com/Alabed98/AboKiller/releases/download/v1.1.0/app.apk",
            "https://github.com:8443/Alabed98/AboKiller/releases/download/v1.1.0/app.apk",
            "https://evil.example.com/update.apk",
        )
        for (url in blockedUrls) {
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = false,
                ),
            ).isFalse()
        }
    }

    @Test
    fun `rejects direct CDN hosts in manifest apkUrl and on hop 0`() {
        val cdnUrls = listOf(
            "https://objects.githubusercontent.com/github-production-release-asset-123/AboCheck-1.1.0.apk",
            "https://release-assets.githubusercontent.com/github-production-release-asset-123/AboCheck-1.1.0.apk",
        )

        for (cdnUrl in cdnUrls) {
            val manifestJson = """
                {
                  "versionCode": 2,
                  "versionName": "1.1.0",
                  "apkUrl": "$cdnUrl",
                  "sha256": "$validSha"
                }
            """.trimIndent()

            assertThat(UpdateManifestParser.parse(manifestJson, owner, repo)).isNull()
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = cdnUrl,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = false,
                ),
            ).isFalse()
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = cdnUrl,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = true,
                    isRedirect = false,
                ),
            ).isFalse()
        }
    }

    @Test
    fun `requires strict releases download path with filename for apkUrl on hop 0`() {
        val invalidApkUrls = listOf(
            "https://github.com/Alabed98/AboKiller/releases/tag/v1.1.0",
            "https://github.com/Alabed98/AboKiller/releases/tag/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com/Alabed98/AboKiller/releases/latest/download/AboCheck-1.1.0.apk",
            "https://github.com/Alabed98/AboKiller/releases/download/",
            "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/",
            "https://github.com/Alabed98/AboKiller/releases/download/%20",
        )

        for (invalidUrl in invalidApkUrls) {
            val json = """
                {
                  "versionCode": 2,
                  "versionName": "1.1.0",
                  "apkUrl": "$invalidUrl",
                  "sha256": "$validSha"
                }
            """.trimIndent()
            assertThat(UpdateManifestParser.parse(json, owner, repo)).isNull()
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = invalidUrl,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = false,
                ),
            ).isFalse()
        }

        val validApkUrl = "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk"
        val validJson = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "apkUrl": "$validApkUrl",
              "sha256": "$validSha"
            }
        """.trimIndent()
        val parsed = UpdateManifestParser.parse(validJson, owner, repo)
        assertThat(parsed).isNotNull()
        assertThat(parsed?.apkUrl).isEqualTo(validApkUrl)
    }

    @Test
    fun `allows CDN redirects with non-empty path for manifest and apk but rejects root or empty paths`() {
        val validRedirectCdnUrls = listOf(
            "https://objects.githubusercontent.com/github-production-release-asset-123/AboCheck-1.1.0.apk?X-Amz-Signature=abc",
            "https://objects.githubusercontent.com:443/github-production-release-asset-123/update.json",
            "https://release-assets.githubusercontent.com/github-production-release-asset-123/AboCheck-1.1.0.apk",
            "https://release-assets.githubusercontent.com:443/github-production-release-asset-123/update.json",
        )

        for (url in validRedirectCdnUrls) {
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = true,
                    isRedirect = true,
                ),
            ).isTrue()
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = true,
                ),
            ).isTrue()
        }

        val validGitHubRedirect = "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/update.json"
        assertThat(
            UpdateManifestParser.isAllowedUpdateUrl(
                rawUrl = validGitHubRedirect,
                repoOwner = owner,
                repoName = repo,
                isManifestRequest = true,
                isRedirect = true,
            ),
        ).isTrue()

        val emptyPathCdnRedirects = listOf(
            "https://objects.githubusercontent.com/",
            "https://objects.githubusercontent.com",
            "https://objects.githubusercontent.com//",
            "https://release-assets.githubusercontent.com/",
            "https://release-assets.githubusercontent.com",
            "https://release-assets.githubusercontent.com//",
        )
        for (url in emptyPathCdnRedirects) {
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = true,
                    isRedirect = true,
                ),
            ).isFalse()
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = true,
                ),
            ).isFalse()
        }
    }

    @Test
    fun `rejects manipulated rawAuthority including non-443 ports, userinfo and encoding tricks`() {
        val manipulatedAuthorities = listOf(
            "https://github.com:8443/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com:80/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com:0443/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com:/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://user@github.com/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://user:pass@github.com:443/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://@github.com/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com./Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com%20/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com%3a443/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://github.com%40evil.com/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
            "https://objects.githubusercontent.com:0443/asset/file.apk",
            "https://objects.githubusercontent.com:/asset/file.apk",
            "https://user@objects.githubusercontent.com/asset/file.apk",
        )

        for (url in manipulatedAuthorities) {
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = false,
                ),
            ).isFalse()
            assertThat(
                UpdateManifestParser.isAllowedUpdateUrl(
                    rawUrl = url,
                    repoOwner = owner,
                    repoName = repo,
                    isManifestRequest = false,
                    isRedirect = true,
                ),
            ).isFalse()
        }
    }

    @Test
    fun `parses valid update manifest even with leading UTF-8 BOM`() {
        val jsonWithBom = "\uFEFF" + """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "apkUrl": "https://github.com/Alabed98/AboKiller/releases/download/v1.1.0/AboCheck-1.1.0.apk",
              "sha256": "$validSha",
              "releaseNotes": "Fehlerbehebungen"
            }
        """.trimIndent()

        val manifest = UpdateManifestParser.parse(jsonWithBom, owner, repo)
        assertThat(manifest).isNotNull()
        assertThat(manifest?.versionCode).isEqualTo(2)
    }
}
