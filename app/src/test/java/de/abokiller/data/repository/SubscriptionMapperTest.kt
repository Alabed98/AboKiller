package de.abokiller.data.repository

import com.google.common.truth.Truth.assertThat
import de.abokiller.data.local.entity.ReminderOffsetEntity
import de.abokiller.data.local.entity.SubscriptionWithReminders
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import java.time.Instant
import java.time.LocalDate
import org.junit.Test

class SubscriptionMapperTest {

    @Test
    fun `roundtrip between domain Subscription and Room entities preserves all fields`() {
        val created = Instant.parse("2026-01-10T10:00:00Z")
        val updated = Instant.parse("2026-02-15T14:30:00Z")
        val statusChanged = Instant.parse("2026-02-15T14:25:00Z")

        val original = Subscription(
            id = 7L,
            uuid = "11111111-2222-3333-4444-555555555555",
            name = "Fitnessstudio",
            provider = "Fit AG",
            category = SubscriptionCategory.FITNESS,
            priceCents = 3490L,
            currencyCode = "EUR",
            billingInterval = BillingInterval.MONTHLY,
            customIntervalLabel = null,
            status = SubscriptionStatus.ACTIVE,
            startDate = LocalDate.of(2025, 3, 1),
            nextPaymentDate = LocalDate.of(2026, 3, 1),
            cancellationDeadline = LocalDate.of(2026, 11, 30),
            contractEndDate = LocalDate.of(2026, 12, 31),
            noticePeriodText = "1 Monat zum Vertragsende",
            autoRenew = true,
            reminderDaysBefore = listOf(30, 14, 3),
            reminderHour = 10,
            reminderMinute = 15,
            cancellationUrl = "https://fit-ag.example.de/cancel",
            notes = "Mitgliedsausweis im Geldbeutel",
            createdAt = created,
            updatedAt = updated,
            statusChangedAt = statusChanged,
            isTrial = true,
            customerNumber = "KD-987654",
            cancellationEmail = "kuendigung@fit-ag.example.de",
            isMonthlyCancellable = true,
        )

        val entity = SubscriptionMapper.toEntity(original)
        val reminderEntities = listOf(
            ReminderOffsetEntity(id = 1L, subscriptionId = 7L, daysBefore = 3, isEnabled = true),
            ReminderOffsetEntity(id = 2L, subscriptionId = 7L, daysBefore = 30, isEnabled = true),
            ReminderOffsetEntity(id = 3L, subscriptionId = 7L, daysBefore = 14, isEnabled = true),
            ReminderOffsetEntity(id = 4L, subscriptionId = 7L, daysBefore = 7, isEnabled = false),
        )

        val mappedBack = SubscriptionWithReminders(entity, reminderEntities).toDomain()

        assertThat(mappedBack).isEqualTo(original)
    }

    @Test
    fun `toDomain filters disabled reminders and sorts daysBefore descending without duplicates`() {
        val domain = Subscription(
            id = 2L,
            uuid = "uuid-2",
            name = "Streaming",
            category = SubscriptionCategory.STREAMING,
            priceCents = 1299L,
            billingInterval = BillingInterval.MONTHLY,
        )
        val entity = SubscriptionMapper.toEntity(domain)
        val reminders = listOf(
            ReminderOffsetEntity(id = 10L, subscriptionId = 2L, daysBefore = 3, isEnabled = true),
            ReminderOffsetEntity(id = 11L, subscriptionId = 2L, daysBefore = 30, isEnabled = true),
            ReminderOffsetEntity(id = 12L, subscriptionId = 2L, daysBefore = 14, isEnabled = false),
            ReminderOffsetEntity(id = 13L, subscriptionId = 2L, daysBefore = 3, isEnabled = true),
            ReminderOffsetEntity(id = 14L, subscriptionId = 2L, daysBefore = 7, isEnabled = true),
        )

        val result = SubscriptionMapper.toDomain(entity, reminders)

        assertThat(result.reminderDaysBefore).containsExactly(30, 7, 3).inOrder()
    }
}
