package de.abokiller.domain

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.ValidationError
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import org.junit.Test
import java.time.LocalDate

class ValidateSubscriptionUseCaseTest {

    private val useCase = ValidateSubscriptionUseCase()

    @Test
    fun `valid subscription passes validation`() {
        val sub = validSubscription(
            provider = "Netflix International B.V.",
            cancellationUrl = "https://www.netflix.com/cancelplan?ref=account",
            notes = "Kundennummer im Ordner.\nKündigung monatlich möglich.",
            startDate = LocalDate.of(2025, 1, 1),
            cancellationDeadline = LocalDate.of(2026, 12, 1),
        )

        val result = useCase(sub)

        assertThat(result.isValid).isTrue()
        assertThat(result.errors).isEmpty()
    }

    @Test
    fun `rejects blank, overlong and control-character names`() {
        assertThat(useCase(validSubscription(name = "   ")).errors)
            .contains(ValidationError.NAME_BLANK)
        assertThat(useCase(validSubscription(name = "a".repeat(101))).errors)
            .contains(ValidationError.NAME_TOO_LONG)
        assertThat(useCase(validSubscription(name = "Netflix\u0000")).errors)
            .contains(ValidationError.NAME_INVALID_CONTROL_CHARS)
        assertThat(useCase(validSubscription(name = "a".repeat(100))).isValid).isTrue()
    }

    @Test
    fun `validates price boundaries in cents`() {
        assertThat(useCase(validSubscription(priceCents = 0L)).isValid).isTrue()
        assertThat(useCase(validSubscription(priceCents = 99_999_999L)).isValid).isTrue()
        assertThat(useCase(validSubscription(priceCents = -1L)).errors)
            .contains(ValidationError.PRICE_OUT_OF_RANGE)
        assertThat(useCase(validSubscription(priceCents = 100_000_000L)).errors)
            .contains(ValidationError.PRICE_OUT_OF_RANGE)
    }

    @Test
    fun `validates notes length and allows newlines while rejecting other control chars`() {
        assertThat(useCase(validSubscription(notes = "a".repeat(2000))).isValid).isTrue()
        assertThat(useCase(validSubscription(notes = "Zeile 1\nZeile 2\r\n\tTab")).isValid).isTrue()
        assertThat(useCase(validSubscription(notes = "a".repeat(2001))).errors)
            .contains(ValidationError.NOTES_TOO_LONG)
        assertThat(useCase(validSubscription(notes = "Text\u0007Alarm")).errors)
            .contains(ValidationError.NOTES_INVALID_CONTROL_CHARS)
    }

    @Test
    fun `rejects dangerous and non-https cancellation URLs`() {
        val maliciousUrls = listOf(
            "http://netflix.com/cancel",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "intent://scan/#Intent;scheme=zxing;end",
            "tel:+49123456789",
            "https://netflix.com@evil.tld",
            "https://user:pass@netflix.com/cancel",
            "https://localhost/cancel",
            "https://netflix.com/cancel plan",
            "ftp://example.com/file",
            "not-a-url",
        )

        for (url in maliciousUrls) {
            val result = useCase(validSubscription(cancellationUrl = url))
            assertThat(result.errors).contains(ValidationError.CANCELLATION_URL_INVALID)
        }
    }

    @Test
    fun `rejects cancellation URL longer than 500 characters`() {
        val tooLongUrl = "https://example.com/" + "a".repeat(490)
        assertThat(useCase(validSubscription(cancellationUrl = tooLongUrl)).errors)
            .contains(ValidationError.CANCELLATION_URL_TOO_LONG)
    }

    @Test
    fun `validates allowed date boundaries 1970 to 2100`() {
        assertThat(
            useCase(
                validSubscription(
                    startDate = LocalDate.of(1970, 1, 1),
                    cancellationDeadline = LocalDate.of(2100, 12, 31),
                ),
            ).isValid,
        ).isTrue()

        assertThat(useCase(validSubscription(startDate = LocalDate.of(1969, 12, 31))).errors)
            .contains(ValidationError.START_DATE_OUT_OF_RANGE)
        assertThat(
            useCase(validSubscription(cancellationDeadline = LocalDate.of(2101, 1, 1))).errors,
        ).contains(ValidationError.CANCELLATION_DEADLINE_OUT_OF_RANGE)
    }

    @Test
    fun `validates reminder days count, range and custom reminder time`() {
        assertThat(useCase(validSubscription(reminderDays = listOf(365, 30, 14, 3, 0))).isValid)
            .isTrue()
        assertThat(
            useCase(validSubscription(reminderDays = listOf(60, 30, 14, 7, 3, 1))).errors,
        ).contains(ValidationError.REMINDER_DAYS_TOO_MANY)
        assertThat(useCase(validSubscription(reminderDays = listOf(-1))).errors)
            .contains(ValidationError.REMINDER_DAYS_OUT_OF_RANGE)
        assertThat(useCase(validSubscription(reminderDays = listOf(366))).errors)
            .contains(ValidationError.REMINDER_DAYS_OUT_OF_RANGE)

        assertThat(useCase(validSubscription(reminderHour = 9, reminderMinute = null)).errors)
            .contains(ValidationError.REMINDER_TIME_INVALID)
        assertThat(useCase(validSubscription(reminderHour = 24, reminderMinute = 0)).errors)
            .contains(ValidationError.REMINDER_TIME_INVALID)
        assertThat(useCase(validSubscription(reminderHour = 9, reminderMinute = 60)).errors)
            .contains(ValidationError.REMINDER_TIME_INVALID)
    }

    @Test
    fun `validates cancellation email strictly against header injection, multi-recipient and invalid domains`() {
        val validEmails = listOf(
            "kuendigung@anbieter.de",
            "vor.nach+abo@sub.anbieter-1.example.com",
            "  service_team@provider.org  ",
        )
        for (email in validEmails) {
            val result = useCase(validSubscription(cancellationEmail = email))
            assertThat(result.isValid).isTrue()
            assertThat(result.cancellationEmailError).isNull()
        }

        val overlongEmail = "a".repeat(64) + "@" + "b".repeat(60) + "." + "c".repeat(60) + "." + "d".repeat(60) + ".example.de"
        val overlongLocalPart = "a".repeat(65) + "@example.de"
        val invalidEmails = listOf(
            "a@b.de\r\nBcc:x@y.de",
            "a@b.de\nSubject:evil",
            "a@b.de\u0000",
            "a@b.de,c@d.de",
            "a@b.de;c@d.de",
            "\"quoted\"@example.de",
            "<a@b.de>",
            "user@localhost",
            ".leading@example.de",
            "trailing.@example.de",
            "double..dot@example.de",
            "two@@example.de",
            "space in@example.de",
            overlongEmail,
            overlongLocalPart,
        )
        for (email in invalidEmails) {
            val result = useCase(validSubscription(cancellationEmail = email))
            assertThat(result.errors).contains(ValidationError.CANCELLATION_EMAIL_INVALID)
            assertThat(result.cancellationEmailError).isEqualTo(ValidationError.CANCELLATION_EMAIL_INVALID)
        }
    }

    @Test
    fun `validates customer number length and rejects control characters`() {
        assertThat(useCase(validSubscription(customerNumber = "KD-" + "1".repeat(61))).isValid).isTrue()

        val tooLong = useCase(validSubscription(customerNumber = "1".repeat(65)))
        assertThat(tooLong.errors).contains(ValidationError.CUSTOMER_NUMBER_TOO_LONG)
        assertThat(tooLong.customerNumberError).isEqualTo(ValidationError.CUSTOMER_NUMBER_TOO_LONG)

        val controlChars = useCase(validSubscription(customerNumber = "KD-123\u0000"))
        assertThat(controlChars.errors).contains(ValidationError.CUSTOMER_NUMBER_INVALID_CONTROL_CHARS)
        assertThat(controlChars.customerNumberError)
            .isEqualTo(ValidationError.CUSTOMER_NUMBER_INVALID_CONTROL_CHARS)
    }

    @Test
    fun `sanitize trims texts, converts blanks to null and deduplicates reminder days`() {
        val raw = validSubscription(
            name = "  Netflix  ",
            provider = "   ",
            cancellationUrl = "  https://netflix.com/cancel  ",
            customerNumber = "  KD-42  ",
            cancellationEmail = "  kuendigung@netflix.example.de  ",
            notes = "  ",
            reminderDays = listOf(3, 30, 14, 3),
        )

        val sanitized = useCase.sanitize(raw)

        assertThat(sanitized.name).isEqualTo("Netflix")
        assertThat(sanitized.provider).isNull()
        assertThat(sanitized.cancellationUrl).isEqualTo("https://netflix.com/cancel")
        assertThat(sanitized.customerNumber).isEqualTo("KD-42")
        assertThat(sanitized.cancellationEmail).isEqualTo("kuendigung@netflix.example.de")
        assertThat(sanitized.notes).isNull()
        assertThat(sanitized.reminderDaysBefore).containsExactly(30, 14, 3).inOrder()
    }

    private fun validSubscription(
        name: String = "Netflix",
        provider: String? = null,
        priceCents: Long = 1399L,
        cancellationUrl: String? = null,
        customerNumber: String? = null,
        cancellationEmail: String? = null,
        notes: String? = null,
        startDate: LocalDate? = null,
        cancellationDeadline: LocalDate? = null,
        reminderDays: List<Int> = Subscription.DEFAULT_REMINDER_DAYS,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
    ) = Subscription(
        name = name,
        provider = provider,
        category = SubscriptionCategory.STREAMING,
        priceCents = priceCents,
        billingInterval = BillingInterval.MONTHLY,
        startDate = startDate,
        cancellationDeadline = cancellationDeadline,
        reminderDaysBefore = reminderDays,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        cancellationUrl = cancellationUrl,
        customerNumber = customerNumber,
        cancellationEmail = cancellationEmail,
        notes = notes,
    )
}
