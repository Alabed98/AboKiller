package de.abokiller.domain.usecase

import de.abokiller.domain.model.DeadlineState
import de.abokiller.domain.model.Subscription
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * Bewertet den Friststatus eines Abonnements anhand reiner Kalendertage ([LocalDate]),
 * um Zeitumstellungs-Effekte (23h-/25h-Tage) auszuschließen.
 */
class EvaluateDeadlineUseCase @Inject constructor(
    private val clock: Clock,
) {
    operator fun invoke(subscription: Subscription): DeadlineState {
        if (!subscription.status.isActiveForCostsAndReminders) {
            return DeadlineState.Inactive
        }

        val deadline = subscription.cancellationDeadline
        if (deadline == null) {
            return if (subscription.isMonthlyCancellable && !subscription.isTrial) {
                DeadlineState.MonthlyCancellable
            } else {
                DeadlineState.Missing
            }
        }
        val today = LocalDate.now(clock)
        val daysRemaining = ChronoUnit.DAYS.between(today, deadline)

        return when {
            daysRemaining < 0L -> DeadlineState.Overdue(
                deadline = deadline,
                daysOverdue = -daysRemaining,
            )
            daysRemaining == 0L -> DeadlineState.DueToday(deadline = deadline)
            daysRemaining <= URGENT_THRESHOLD_DAYS -> DeadlineState.Urgent(
                deadline = deadline,
                daysRemaining = daysRemaining,
            )
            daysRemaining <= UPCOMING_THRESHOLD_DAYS -> DeadlineState.Upcoming(
                deadline = deadline,
                daysRemaining = daysRemaining,
            )
            else -> DeadlineState.Safe(
                deadline = deadline,
                daysRemaining = daysRemaining,
            )
        }
    }

    companion object {
        const val URGENT_THRESHOLD_DAYS: Long = 7L
        const val UPCOMING_THRESHOLD_DAYS: Long = 30L
    }
}
