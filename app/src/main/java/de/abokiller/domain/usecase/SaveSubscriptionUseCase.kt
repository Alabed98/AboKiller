package de.abokiller.domain.usecase

import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.ValidationError
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import java.time.Clock
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/**
 * Ergebnis beim Anlegen oder Bearbeiten eines Abonnements.
 */
sealed interface SaveSubscriptionResult {
    data class Success(val subscription: Subscription) : SaveSubscriptionResult
    data class ValidationFailed(val errors: List<ValidationError>) : SaveSubscriptionResult
}

/**
 * Validiert, speichert ein Abonnement und plant zugehörige Erinnerungen idempotent neu
 * (zuerst alte Erinnerungen abbrechen, danach aktive neu planen).
 */
class SaveSubscriptionUseCase @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val validateSubscriptionUseCase: ValidateSubscriptionUseCase,
    private val clock: Clock,
) {
    suspend operator fun invoke(subscription: Subscription): SaveSubscriptionResult {
        val validation = validateSubscriptionUseCase(subscription)
        if (!validation.isValid) {
            return SaveSubscriptionResult.ValidationFailed(validation.errors)
        }

        val sanitized = validateSubscriptionUseCase.sanitize(subscription)
        val existing = if (sanitized.id > 0L) {
            subscriptionRepository.getById(sanitized.id)
        } else {
            null
        }
        val now = clock.instant()

        val resolvedUuid = sanitized.uuid.ifBlank {
            existing?.uuid?.ifBlank { null } ?: UUID.randomUUID().toString()
        }
        val resolvedCreatedAt = existing?.createdAt
            ?: sanitized.createdAt.takeIf { it != Instant.EPOCH }
            ?: now
        val resolvedStatusChangedAt = when {
            existing != null && existing.status != sanitized.status -> now
            existing != null -> existing.statusChangedAt
            else -> sanitized.statusChangedAt
        }

        val toPersist = sanitized.copy(
            uuid = resolvedUuid,
            createdAt = resolvedCreatedAt,
            updatedAt = now,
            statusChangedAt = resolvedStatusChangedAt,
        )

        val persistedId = subscriptionRepository.upsert(toPersist)
        val persisted = toPersist.copy(id = persistedId)

        // Idempotente Erinnerungsplanung: bestehende Alarme immer zuerst abbrechen.
        reminderScheduler.cancelForSubscription(persistedId)
        if (persisted.status.isActiveForCostsAndReminders && persisted.cancellationDeadline != null) {
            val prefs = userPreferencesRepository.getPreferences()
            reminderScheduler.scheduleForSubscription(
                subscription = persisted,
                defaultReminderHour = prefs.defaultReminderHour,
                defaultReminderMinute = prefs.defaultReminderMinute,
            )
        }

        return SaveSubscriptionResult.Success(persisted)
    }
}
