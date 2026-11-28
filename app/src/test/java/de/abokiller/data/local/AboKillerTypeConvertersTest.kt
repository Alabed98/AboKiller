package de.abokiller.data.local

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException
import org.junit.Assert.assertThrows
import org.junit.Test

class AboKillerTypeConvertersTest {

    private val converters = AboKillerTypeConverters()

    @Test
    fun localDate_roundtripStandardAndLeapYearDates() {
        val dates = listOf(
            LocalDate.of(2024, 2, 29), // Schaltjahr
            LocalDate.of(2026, 3, 5), // Einstelliger Monat & Tag (ISO-Padding prüfen)
            LocalDate.of(2026, 12, 31), // Jahresende
            LocalDate.of(2027, 1, 1), // Jahresanfang
        )

        for (date in dates) {
            val serialized = converters.fromLocalDate(date)
            assertThat(serialized).isNotNull()
            assertThat(converters.toLocalDate(serialized)).isEqualTo(date)
        }

        assertThat(converters.fromLocalDate(LocalDate.of(2024, 2, 29))).isEqualTo("2024-02-29")
        assertThat(converters.fromLocalDate(LocalDate.of(2026, 3, 5))).isEqualTo("2026-03-05")
    }

    @Test
    fun localDate_isoStringsSortChronologically() {
        val serializedDates = listOf(
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2024, 2, 29),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2026, 3, 5),
        ).mapNotNull { converters.fromLocalDate(it) }

        assertThat(serializedDates.sorted()).containsExactly(
            "2024-02-29",
            "2026-03-05",
            "2026-12-31",
            "2027-01-01",
        ).inOrder()
    }

    @Test
    fun localDate_nullAndInvalidValues() {
        assertThat(converters.fromLocalDate(null)).isNull()
        assertThat(converters.toLocalDate(null)).isNull()
        assertThrows(DateTimeParseException::class.java) {
            converters.toLocalDate("29.02.2024")
        }
    }

    @Test
    fun instant_roundtripAndNullHandling() {
        val instants = listOf(
            Instant.EPOCH,
            Instant.parse("2026-11-20T08:00:00.123Z"),
            Instant.parse("2024-02-29T23:59:59.999Z"),
        )

        for (instant in instants) {
            val millis = converters.fromInstant(instant)
            assertThat(millis).isEqualTo(instant.toEpochMilli())
            assertThat(converters.toInstant(millis)).isEqualTo(instant)
        }

        assertThat(converters.fromInstant(null)).isNull()
        assertThat(converters.toInstant(null)).isNull()
    }

    @Test
    fun subscriptionStatus_roundtripAndStableDbValues() {
        val expectedDbValues = mapOf(
            SubscriptionStatus.ACTIVE to "ACTIVE",
            SubscriptionStatus.PAUSED to "PAUSED",
            SubscriptionStatus.CANCELLED to "CANCELLED",
            SubscriptionStatus.ENDED to "ENDED",
            SubscriptionStatus.ARCHIVED to "ARCHIVED",
        )

        assertThat(SubscriptionStatus.entries).containsExactlyElementsIn(expectedDbValues.keys)
        for ((status, expectedCode) in expectedDbValues) {
            val dbValue = converters.fromSubscriptionStatus(status)
            assertThat(dbValue).isEqualTo(expectedCode)
            assertThat(converters.toSubscriptionStatus(dbValue)).isEqualTo(status)
        }

        assertThat(converters.fromSubscriptionStatus(null)).isNull()
        assertThat(converters.toSubscriptionStatus(null)).isNull()
    }

    @Test
    fun billingInterval_roundtripAndStableDbValues() {
        val expectedDbValues = mapOf(
            BillingInterval.WEEKLY to "WEEKLY",
            BillingInterval.MONTHLY to "MONTHLY",
            BillingInterval.QUARTERLY to "QUARTERLY",
            BillingInterval.SEMI_ANNUALLY to "SEMI_ANNUALLY",
            BillingInterval.YEARLY to "YEARLY",
            BillingInterval.CUSTOM to "CUSTOM",
        )

        assertThat(BillingInterval.entries).containsExactlyElementsIn(expectedDbValues.keys)
        for ((interval, expectedCode) in expectedDbValues) {
            val dbValue = converters.fromBillingInterval(interval)
            assertThat(dbValue).isEqualTo(expectedCode)
            assertThat(converters.toBillingInterval(dbValue)).isEqualTo(interval)
        }

        assertThat(converters.fromBillingInterval(null)).isNull()
        assertThat(converters.toBillingInterval(null)).isNull()
    }

    @Test
    fun subscriptionCategory_roundtripAndStableDbValues() {
        val expectedDbValues = mapOf(
            SubscriptionCategory.STREAMING to "STREAMING",
            SubscriptionCategory.FITNESS to "FITNESS",
            SubscriptionCategory.SOFTWARE to "SOFTWARE",
            SubscriptionCategory.TELECOM to "TELECOM",
            SubscriptionCategory.INSURANCE to "INSURANCE",
            SubscriptionCategory.NEWS_MEDIA to "NEWS_MEDIA",
            SubscriptionCategory.MOBILITY to "MOBILITY",
            SubscriptionCategory.UTILITIES to "UTILITIES",
            SubscriptionCategory.OTHER to "OTHER",
        )

        assertThat(SubscriptionCategory.entries).containsExactlyElementsIn(expectedDbValues.keys)
        for ((category, expectedCode) in expectedDbValues) {
            val dbValue = converters.fromSubscriptionCategory(category)
            assertThat(dbValue).isEqualTo(expectedCode)
            assertThat(converters.toSubscriptionCategory(dbValue)).isEqualTo(category)
        }

        assertThat(converters.fromSubscriptionCategory(null)).isNull()
        assertThat(converters.toSubscriptionCategory(null)).isNull()
    }
}
