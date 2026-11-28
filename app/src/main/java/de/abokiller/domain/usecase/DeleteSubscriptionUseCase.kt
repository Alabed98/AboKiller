package de.abokiller.domain.usecase

import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import javax.inject.Inject

/**
 * Löscht ein Abonnement dauerhaft und storniert vorab alle zugehörigen Erinnerungen.
 */
class DeleteSubscriptionUseCase @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(subscriptionId: Long) {
        reminderScheduler.cancelForSubscription(subscriptionId)
        subscriptionRepository.deleteById(subscriptionId)
    }
}
