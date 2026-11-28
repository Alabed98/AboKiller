package de.abokiller.domain.usecase

import de.abokiller.domain.model.ReminderTrigger
import de.abokiller.domain.model.Subscription
import java.time.Clock
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * Berechnet alle zukünftigen Erinnerungszeitpunkte für ein aktives Abonnement
 * in der aktuellen System-Zeitzone der injizierten [Clock].
 */
class ComputeReminderTriggersUseCase @Inject constructor(
    private val clock: Clock,
) {
    operator fun invoke(
        subscription: Subscription,
        defaultReminderHour: Int = DEFAULT_REMINDER_HOUR,
        defaultReminderMinute: Int = DEFAULT_REMINDER_MINUTE,
    ): List<ReminderTrigger> {
        if (!subscription.status.isActiveForCostsAndReminders) {
            return emptyList()
        }

        val deadline = subscription.cancellationDeadline ?: return emptyList()

        val hour = subscription.reminderHour ?: defaultReminderHour
        val minute = subscription.reminderMinute ?: defaultReminderMinute
        val reminderTime = LocalTime.of(hour, minute)
        val zoneId = clock.zone
        val now = clock.instant()

        return subscription.reminderDaysBefore
            .asSequence()
            .filter { it in MIN_DAYS_BEFORE..MAX_DAYS_BEFORE }
            .distinct()
            .map { daysBefore ->
                val triggerDate = deadline.minusDays(daysBefore.toLong())
                val triggerAt = ZonedDateTime.of(triggerDate, reminderTime, zoneId).toInstant()
                ReminderTrigger(
                    subscriptionId = subscription.id,
                    daysBefore = daysBefore,
                    triggerAt = triggerAt,
                    cancellationDeadline = deadline,
                )
            }
            .filter { it.triggerAt.isAfter(now) }
            .sortedBy { it.triggerAt }
            .toList()
    }

    companion object {
        const val DEFAULT_REMINDER_HOUR: Int = 9
        const val DEFAULT_REMINDER_MINUTE: Int = 0
        const val MIN_DAYS_BEFORE: Int = 0
        const val MAX_DAYS_BEFORE: Int = 365
    }
}
