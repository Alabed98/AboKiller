package de.abokiller.data.export

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.usecase.ValidateSubscriptionUseCase
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.junit.Test

class BackupJsonCodecTest {

    private val validator = ValidateSubscriptionUseCase()
    private val exportedAt = Instant.parse("2026-11-21T12:00:00Z")

    @Test
    fun `roundtrip preserves all domain fields including German umlauts, escapes, BOM and omits SQLite id`() {
        val regular = Subscription(
            id = 42L,
            uuid = "11111111-2222-4333-8444-555555555555",
            name = "Fitnessstudio \"Fit & Aktiv\"",
            provider = "Müller GmbH \\ Süd",
            category = SubscriptionCategory.FITNESS,
            priceCents = 3490L,
            currencyCode = "EUR",
            billingInterval = BillingInterval.MONTHLY,
            customIntervalLabel = null,
            status = SubscriptionStatus.ACTIVE,
            startDate = LocalDate.of(2025, 1, 15),
            nextPaymentDate = LocalDate.of(2026, 12, 15),
            cancellationDeadline = LocalDate.of(2026, 12, 1),
            contractEndDate = LocalDate.of(2026, 12, 31),
            noticePeriodText = "1 Monat zum Monatsende",
            autoRenew = true,
            reminderDaysBefore = listOf(30, 14, 3),
            reminderHour = 8,
            reminderMinute = 30,
            cancellationUrl = "https://fit-aktiv.example.de/kuendigung?id=1",
            notes = "Zeile 1 mit ÄÖÜß\nZeile 2 mit \"Zitat\" und \tTab",
            createdAt = Instant.parse("2025-01-15T09:00:00Z"),
            updatedAt = Instant.parse("2026-11-01T10:15:00Z"),
            statusChangedAt = Instant.parse("2025-01-15T09:00:00Z"),
            isTrial = false,
            customerNumber = "KD-987654",
            cancellationEmail = "kuendigung@fit-aktiv.example.de",
            isMonthlyCancellable = true,
        )
        val trial = Subscription(
            id = 99L,
            uuid = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee",
            name = "Streaming Probeabo",
            category = SubscriptionCategory.STREAMING,
            priceCents = 1399L,
            billingInterval = BillingInterval.MONTHLY,
            status = SubscriptionStatus.ACTIVE,
            cancellationDeadline = LocalDate.of(2026, 12, 10),
            reminderDaysBefore = listOf(3, 1, 0),
            createdAt = Instant.parse("2026-11-20T08:00:00Z"),
            updatedAt = Instant.parse("2026-11-20T08:00:00Z"),
            isTrial = true,
            isMonthlyCancellable = false,
        )

        val encoded = BackupJsonCodec.encode(listOf(regular, trial), exportedAt)
        assertThat(encoded).doesNotContain("\"id\"")

        // Führendes UTF-8-BOM wird sauber toleriert
        val decoded = BackupJsonCodec.decode("\uFEFF$encoded", validator)

        assertThat(decoded).isInstanceOf(BackupParseResult.Success::class.java)
        val payload = (decoded as BackupParseResult.Success).payload
        assertThat(payload.schemaVersion).isEqualTo(BackupJsonCodec.SCHEMA_VERSION)
        assertThat(payload.exportedAt).isEqualTo(exportedAt)
        assertThat(payload.subscriptions).containsExactly(
            regular.copy(id = 0L),
            trial.copy(id = 0L),
        ).inOrder()
    }

    @Test
    fun `rejects malformed json, wrong app identifier, unsupported version and empty file`() {
        assertThat(BackupJsonCodec.decode("{not-json", validator))
            .isEqualTo(BackupParseResult.Failure(BackupError.INVALID_FORMAT))

        val wrongApp = """
            {
              "schemaVersion": 1,
              "app": "AndereApp",
              "exportedAt": "2026-11-21T12:00:00Z",
              "subscriptions": []
            }
        """.trimIndent()
        assertThat(BackupJsonCodec.decode(wrongApp, validator))
            .isEqualTo(BackupParseResult.Failure(BackupError.INVALID_FORMAT))

        val newerVersion = """
            {
              "schemaVersion": 2,
              "app": "AboCheck",
              "exportedAt": "2026-11-21T12:00:00Z",
              "subscriptions": []
            }
        """.trimIndent()
        assertThat(BackupJsonCodec.decode(newerVersion, validator))
            .isEqualTo(BackupParseResult.Failure(BackupError.UNSUPPORTED_VERSION))

        val emptyBackup = BackupJsonCodec.encode(emptyList(), exportedAt)
        assertThat(BackupJsonCodec.decode(emptyBackup, validator))
            .isEqualTo(BackupParseResult.Failure(BackupError.EMPTY_FILE))
    }

    @Test
    fun `rejects backups exceeding max subscriptions or nesting depth`() {
        val tooMany = (1..1_001).map { idx ->
            sampleSubscription(uuid = UUID.randomUUID().toString(), name = "Abo $idx")
        }
        val encoded = BackupJsonCodec.encode(tooMany, exportedAt)
        assertThat(BackupJsonCodec.decode(encoded, validator))
            .isEqualTo(BackupParseResult.Failure(BackupError.FILE_TOO_LARGE))

        val deepNested = "[".repeat(20) + "]".repeat(20)
        assertThat(BackupJsonCodec.decode(deepNested, validator))
            .isEqualTo(BackupParseResult.Failure(BackupError.INVALID_FORMAT))
    }

    @Test
    fun `rejects duplicate uuids inside the same backup file`() {
        val dupUuid = "11111111-2222-4333-8444-555555555555"
        val encoded = BackupJsonCodec.encode(
            listOf(
                sampleSubscription(uuid = dupUuid, name = "Abo 1"),
                sampleSubscription(uuid = dupUuid, name = "Abo 2"),
            ),
            exportedAt,
        )

        assertThat(BackupJsonCodec.decode(encoded, validator))
            .isEqualTo(BackupParseResult.Failure(BackupError.CORRUPTED_DATA))
    }

    @Test
    fun `fails closed on invalid url, crlf email, negative price or non-eur currency in any entry`() {
        val validOne = sampleSubscription(uuid = "11111111-2222-4333-8444-555555555555", name = "Gut")

        val badUrl = sampleSubscription(
            uuid = "22222222-2222-4333-8444-555555555555",
            name = "HttpUrl",
            cancellationUrl = "http://insecure.example.de/cancel",
        )
        assertThat(
            BackupJsonCodec.decode(BackupJsonCodec.encode(listOf(validOne, badUrl), exportedAt), validator),
        ).isEqualTo(BackupParseResult.Failure(BackupError.CORRUPTED_DATA))

        val crlfEmail = sampleSubscription(
            uuid = "33333333-2222-4333-8444-555555555555",
            name = "CrlfEmail",
            cancellationEmail = "a@b.de\r\nBcc:evil@example.de",
        )
        assertThat(
            BackupJsonCodec.decode(BackupJsonCodec.encode(listOf(validOne, crlfEmail), exportedAt), validator),
        ).isEqualTo(BackupParseResult.Failure(BackupError.CORRUPTED_DATA))

        val negativePrice = sampleSubscription(
            uuid = "44444444-2222-4333-8444-555555555555",
            name = "Negativ",
            priceCents = -100L,
        )
        assertThat(
            BackupJsonCodec.decode(BackupJsonCodec.encode(listOf(validOne, negativePrice), exportedAt), validator),
        ).isEqualTo(BackupParseResult.Failure(BackupError.CORRUPTED_DATA))

        val nonEur = sampleSubscription(
            uuid = "55555555-2222-4333-8444-555555555555",
            name = "USD",
            currencyCode = "USD",
        )
        assertThat(
            BackupJsonCodec.decode(BackupJsonCodec.encode(listOf(validOne, nonEur), exportedAt), validator),
        ).isEqualTo(BackupParseResult.Failure(BackupError.CORRUPTED_DATA))
    }

    private fun sampleSubscription(
        uuid: String,
        name: String,
        priceCents: Long = 999L,
        currencyCode: String = "EUR",
        cancellationUrl: String? = null,
        cancellationEmail: String? = null,
    ) = Subscription(
        id = 0L,
        uuid = uuid,
        name = name,
        category = SubscriptionCategory.STREAMING,
        priceCents = priceCents,
        currencyCode = currencyCode,
        billingInterval = BillingInterval.MONTHLY,
        status = SubscriptionStatus.ACTIVE,
        reminderDaysBefore = listOf(30, 14, 3),
        cancellationUrl = cancellationUrl,
        cancellationEmail = cancellationEmail,
        createdAt = Instant.parse("2026-01-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T10:00:00Z"),
    )
}
