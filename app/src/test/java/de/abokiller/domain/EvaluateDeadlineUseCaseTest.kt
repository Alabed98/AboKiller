package de.abokiller.domain

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.DeadlineState
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.usecase.EvaluateDeadlineUseCase
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class EvaluateDeadlineUseCaseTest {

    private val berlinZone: ZoneId = ZoneId.of("Europe/Berlin")

    @Test
    fun `returns Inactive for all non-active statuses`() {
        val useCase = EvaluateDeadlineUseCase(fixedClock("2026-06-15T10:00:00Z"))
        val inactiveStatuses = listOf(
            SubscriptionStatus.PAUSED,
            SubscriptionStatus.CANCELLED,
            SubscriptionStatus.ENDED,
            SubscriptionStatus.ARCHIVED,
        )

        for (status in inactiveStatuses) {
            val state = useCase(
                subscription(
                    status = status,
                    deadline = LocalDate.of(2026, 6, 16),
                ),
            )
            assertThat(state).isEqualTo(DeadlineState.Inactive)
        }
    }

    @Test
    fun `returns Missing when active subscription has no cancellation deadline`() {
        val useCase = EvaluateDeadlineUseCase(fixedClock("2026-06-15T10:00:00Z"))

        assertThat(useCase(subscription(deadline = null))).isEqualTo(DeadlineState.Missing)
    }

    @Test
    fun `returns MonthlyCancellable without deadline, prefers concrete deadline when set, and keeps trial as Missing`() {
        val useCase = EvaluateDeadlineUseCase(fixedClock("2026-06-15T10:00:00Z"))
        val concreteDate = LocalDate.of(2026, 6, 20)

        assertThat(
            useCase(subscription(deadline = null, isMonthlyCancellable = true)),
        ).isEqualTo(DeadlineState.MonthlyCancellable)

        assertThat(
            useCase(subscription(deadline = concreteDate, isMonthlyCancellable = true)),
        ).isEqualTo(DeadlineState.Urgent(deadline = concreteDate, daysRemaining = 5L))

        assertThat(
            useCase(subscription(deadline = null, isMonthlyCancellable = true, isTrial = true)),
        ).isEqualTo(DeadlineState.Missing)
    }

    @Test
    fun `classifies overdue, due today, urgent, upcoming and safe thresholds accurately`() {
        val useCase = EvaluateDeadlineUseCase(fixedClock("2026-06-15T10:00:00Z"))
        val today = LocalDate.of(2026, 6, 15)

        assertThat(useCase(subscription(deadline = today.minusDays(1))))
            .isEqualTo(DeadlineState.Overdue(deadline = today.minusDays(1), daysOverdue = 1L))
        assertThat(useCase(subscription(deadline = today)))
            .isEqualTo(DeadlineState.DueToday(deadline = today))
        assertThat(useCase(subscription(deadline = today.plusDays(1))))
            .isEqualTo(DeadlineState.Urgent(deadline = today.plusDays(1), daysRemaining = 1L))
        assertThat(useCase(subscription(deadline = today.plusDays(7))))
            .isEqualTo(DeadlineState.Urgent(deadline = today.plusDays(7), daysRemaining = 7L))
        assertThat(useCase(subscription(deadline = today.plusDays(8))))
            .isEqualTo(DeadlineState.Upcoming(deadline = today.plusDays(8), daysRemaining = 8L))
        assertThat(useCase(subscription(deadline = today.plusDays(30))))
            .isEqualTo(DeadlineState.Upcoming(deadline = today.plusDays(30), daysRemaining = 30L))
        assertThat(useCase(subscription(deadline = today.plusDays(31))))
            .isEqualTo(DeadlineState.Safe(deadline = today.plusDays(31), daysRemaining = 31L))
    }

    @Test
    fun `handles leap year and non-leap year February transitions accurately`() {
        val leapYearUseCase = EvaluateDeadlineUseCase(fixedClock("2024-02-28T10:00:00Z"))
        val leapState = leapYearUseCase(subscription(deadline = LocalDate.of(2024, 3, 1)))
        assertThat(leapState).isEqualTo(
            DeadlineState.Urgent(deadline = LocalDate.of(2024, 3, 1), daysRemaining = 2L),
        )

        val normalYearUseCase = EvaluateDeadlineUseCase(fixedClock("2025-02-28T10:00:00Z"))
        val normalState = normalYearUseCase(subscription(deadline = LocalDate.of(2025, 3, 1)))
        assertThat(normalState).isEqualTo(
            DeadlineState.Urgent(deadline = LocalDate.of(2025, 3, 1), daysRemaining = 1L),
        )
    }

    @Test
    fun `handles DST spring forward and fall back weekends without off-by-one errors`() {
        // Sommerzeit-Umstellung Europe/Berlin: 29.03.2026 (23-Stunden-Tag)
        val springUseCase = EvaluateDeadlineUseCase(fixedClock("2026-03-28T12:00:00Z"))
        assertThat(springUseCase(subscription(deadline = LocalDate.of(2026, 3, 30))))
            .isEqualTo(DeadlineState.Urgent(deadline = LocalDate.of(2026, 3, 30), daysRemaining = 2L))

        // Winterzeit-Umstellung Europe/Berlin: 25.10.2026 (25-Stunden-Tag)
        val autumnUseCase = EvaluateDeadlineUseCase(fixedClock("2026-10-24T12:00:00Z"))
        assertThat(autumnUseCase(subscription(deadline = LocalDate.of(2026, 10, 26))))
            .isEqualTo(DeadlineState.Urgent(deadline = LocalDate.of(2026, 10, 26), daysRemaining = 2L))
    }

    private fun fixedClock(isoInstant: String): Clock =
        Clock.fixed(Instant.parse(isoInstant), berlinZone)

    private fun subscription(
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        deadline: LocalDate?,
        isMonthlyCancellable: Boolean = false,
        isTrial: Boolean = false,
    ) = Subscription(
        id = 1L,
        name = "Fitnessstudio",
        category = SubscriptionCategory.FITNESS,
        priceCents = 2999L,
        billingInterval = BillingInterval.MONTHLY,
        status = status,
        cancellationDeadline = deadline,
        isMonthlyCancellable = isMonthlyCancellable,
        isTrial = isTrial,
    )
}
