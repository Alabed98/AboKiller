package de.abokiller.domain

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.usecase.ComputeReminderTriggersUseCase
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ComputeReminderTriggersUseCaseTest {

    private val berlinZone: ZoneId = ZoneId.of("Europe/Berlin")

    @Test
    fun `computes default 30, 14 and 3 day triggers at 09_00 local time sorted chronologically`() {
        val clock = Clock.fixed(Instant.parse("2026-05-01T06:00:00Z"), berlinZone)
        val useCase = ComputeReminderTriggersUseCase(clock)
        val deadline = LocalDate.of(2026, 7, 1)

        val triggers = useCase(subscription(deadline = deadline))

        assertThat(triggers).hasSize(3)
        assertThat(triggers.map { it.daysBefore }).containsExactly(30, 14, 3).inOrder()
        assertThat(triggers[0].triggerAt).isEqualTo(
            ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, berlinZone).toInstant(),
        )
        assertThat(triggers[1].triggerAt).isEqualTo(
            ZonedDateTime.of(2026, 6, 17, 9, 0, 0, 0, berlinZone).toInstant(),
        )
        assertThat(triggers[2].triggerAt).isEqualTo(
            ZonedDateTime.of(2026, 6, 28, 9, 0, 0, 0, berlinZone).toInstant(),
        )
    }

    @Test
    fun `filters out past and exact-now triggers while keeping future triggers`() {
        // Am 17.06.2026 exakt um 09:00 MESZ (= 07:00 UTC):
        // 30-Tage-Trigger (01.06.) ist vorbei, 14-Tage-Trigger (17.06. 09:00) == now (vorbei),
        // nur 3-Tage-Trigger (28.06. 09:00) liegt in der Zukunft.
        val exactNow = ZonedDateTime.of(2026, 6, 17, 9, 0, 0, 0, berlinZone).toInstant()
        val useCase = ComputeReminderTriggersUseCase(Clock.fixed(exactNow, berlinZone))

        val triggers = useCase(subscription(deadline = LocalDate.of(2026, 7, 1)))

        assertThat(triggers.map { it.daysBefore }).containsExactly(3)
    }

    @Test
    fun `uses subscription custom reminder time when specified`() {
        val clock = Clock.fixed(Instant.parse("2026-06-01T06:00:00Z"), berlinZone)
        val useCase = ComputeReminderTriggersUseCase(clock)
        val sub = subscription(
            deadline = LocalDate.of(2026, 6, 10),
            reminderDays = listOf(3),
            reminderHour = 18,
            reminderMinute = 30,
        )

        val triggers = useCase(sub, defaultReminderHour = 9, defaultReminderMinute = 0)

        assertThat(triggers).hasSize(1)
        assertThat(triggers[0].triggerAt).isEqualTo(
            ZonedDateTime.of(2026, 6, 7, 18, 30, 0, 0, berlinZone).toInstant(),
        )
    }

    @Test
    fun `returns empty list for non-active subscriptions or missing deadline`() {
        val clock = Clock.fixed(Instant.parse("2026-05-01T06:00:00Z"), berlinZone)
        val useCase = ComputeReminderTriggersUseCase(clock)

        assertThat(useCase(subscription(deadline = null))).isEmpty()
        for (status in listOf(
            SubscriptionStatus.PAUSED,
            SubscriptionStatus.CANCELLED,
            SubscriptionStatus.ENDED,
            SubscriptionStatus.ARCHIVED,
        )) {
            assertThat(
                useCase(subscription(deadline = LocalDate.of(2026, 7, 1), status = status)),
            ).isEmpty()
        }
    }

    @Test
    fun `deduplicates and ignores out-of-range reminder days`() {
        val clock = Clock.fixed(Instant.parse("2026-05-01T06:00:00Z"), berlinZone)
        val useCase = ComputeReminderTriggersUseCase(clock)
        val sub = subscription(
            deadline = LocalDate.of(2026, 7, 1),
            reminderDays = listOf(14, 14, -1, 400, 3, 3),
        )

        val triggers = useCase(sub)

        assertThat(triggers.map { it.daysBefore }).containsExactly(14, 3).inOrder()
    }

    @Test
    fun `adjusts UTC instants correctly across Berlin DST transitions`() {
        // 28.03.2026 ist MEZ (UTC+1 -> 09:00 = 08:00Z),
        // 29.03.2026 ist MESZ (UTC+2 -> 09:00 = 07:00Z).
        val clock = Clock.fixed(Instant.parse("2026-03-01T06:00:00Z"), berlinZone)
        val useCase = ComputeReminderTriggersUseCase(clock)
        val sub = subscription(
            deadline = LocalDate.of(2026, 3, 30),
            reminderDays = listOf(2, 1),
        )

        val triggers = useCase(sub)

        assertThat(triggers[0].triggerAt).isEqualTo(Instant.parse("2026-03-28T08:00:00Z"))
        assertThat(triggers[1].triggerAt).isEqualTo(Instant.parse("2026-03-29T07:00:00Z"))
    }

    @Test
    fun `handles DST spring gap deterministically for custom 02_30 reminder time`() {
        // Am 29.03.2026 existiert 02:30 in Europe/Berlin nicht -> java.time verschiebt auf 03:30 MESZ (= 01:30Z).
        val clock = Clock.fixed(Instant.parse("2026-03-01T06:00:00Z"), berlinZone)
        val useCase = ComputeReminderTriggersUseCase(clock)
        val sub = subscription(
            deadline = LocalDate.of(2026, 3, 29),
            reminderDays = listOf(0),
            reminderHour = 2,
            reminderMinute = 30,
        )

        val triggers = useCase(sub)

        assertThat(triggers).hasSize(1)
        assertThat(triggers[0].triggerAt).isEqualTo(Instant.parse("2026-03-29T01:30:00Z"))
    }

    @Test
    fun `handles leap year day subtraction correctly`() {
        val clock = Clock.fixed(Instant.parse("2024-02-01T06:00:00Z"), berlinZone)
        val useCase = ComputeReminderTriggersUseCase(clock)
        val sub = subscription(
            deadline = LocalDate.of(2024, 3, 1),
            reminderDays = listOf(1),
        )

        val triggers = useCase(sub)

        assertThat(triggers).hasSize(1)
        assertThat(triggers[0].triggerAt).isEqualTo(
            ZonedDateTime.of(2024, 2, 29, 9, 0, 0, 0, berlinZone).toInstant(),
        )
    }

    private fun subscription(
        deadline: LocalDate?,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        reminderDays: List<Int> = Subscription.DEFAULT_REMINDER_DAYS,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
    ) = Subscription(
        id = 42L,
        name = "Netflix",
        category = SubscriptionCategory.STREAMING,
        priceCents = 1399L,
        billingInterval = BillingInterval.MONTHLY,
        status = status,
        cancellationDeadline = deadline,
        reminderDaysBefore = reminderDays,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
    )
}
