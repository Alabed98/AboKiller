package de.abokiller.ui.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SystemIntentsTest {

    @Test
    fun `extractSafeHttpsHost returns host for valid https URLs`() {
        assertThat(SystemIntents.extractSafeHttpsHost("https://www.netflix.com/cancelplan"))
            .isEqualTo("www.netflix.com")
        assertThat(SystemIntents.extractSafeHttpsHost("  HTTPS://kunden-portal.anbieter.de/vertrag?id=42  "))
            .isEqualTo("kunden-portal.anbieter.de")
    }

    @Test
    fun `extractSafeHttpsHost rejects non-https schemes, credentials, control chars and invalid hosts`() {
        val rejected = listOf(
            null,
            "",
            "   ",
            "http://netflix.com/cancel",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "intent://scan/#Intent;end",
            "tel:+49123456789",
            "https://netflix.com@evil.tld/cancel",
            "https://user:pass@netflix.com/cancel",
            "https://localhost/cancel",
            "https://-bad.example.com/cancel",
            "https://example..com/cancel",
            "https://example.com/path\u0000evil",
            "https://example.com/path\nHeader:x",
            "https://example.com/with space",
            "https://example.com/" + "a".repeat(490),
        )

        for (candidate in rejected) {
            assertThat(SystemIntents.extractSafeHttpsHost(candidate)).isNull()
        }
    }
}
