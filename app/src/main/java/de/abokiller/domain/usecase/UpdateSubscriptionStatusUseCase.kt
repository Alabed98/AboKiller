package de.abokiller.domain.usecase

import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import java.time.Clock
import javax.inject.Inject

/**
 * Ändert den Status eines Abonnements und storniert bzw. reaktiviert zugehörige Erinnerungen.
 */
class UpdateSubscriptionStatusUseCase @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        subscriptionId: Long,
        newStatus: SubscriptionStatus,
    ): Boolean {
        val existing = subscriptionRepository.getById(subscriptionId) ?: return false
        val now = clock.instant()

        subscriptionRepository.updateStatus(
            id = subscriptionId,
            status = newStatus,
            changedAt = now,
        )

        // Bestehende Erinnerungen immer zuerst stornieren (keine Erinnerungen für inaktive Abos).
        reminderScheduler.cancelForSubscription(subscriptionId)

        if (newStatus.isActiveForCostsAndReminders && existing.cancellationDeadline != null) {
            val prefs = userPreferencesRepository.getPreferences()
            val reactivated = existing.copy(
                status = newStatus,
                updatedAt = now,
                statusChangedAt = now,
            )
            reminderScheduler.scheduleForSubscription(
                subscription = reactivated,
                defaultReminderHour = prefs.defaultReminderHour,
                defaultReminderMinute = prefs.defaultReminderMinute,
            )
        }

        return true
    }
}
