package de.abokiller.domain.usecase

import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UpdateCacheCleaner
import de.abokiller.domain.repository.UserPreferencesRepository
import javax.inject.Inject

/**
 * Löscht sämtliche lokal gespeicherten Abonnements, Einstellungen, geplante Erinnerungen
 * sowie zwischengespeicherte APK-Update-Dateien.
 */
class DeleteAllDataUseCase @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val updateCacheCleaner: UpdateCacheCleaner,
) {
    suspend operator fun invoke() {
        reminderScheduler.cancelAll()
        updateCacheCleaner.clearUpdateCache()
        subscriptionRepository.deleteAll()
        userPreferencesRepository.resetAll()
    }
}
