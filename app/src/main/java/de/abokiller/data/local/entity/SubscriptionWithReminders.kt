package de.abokiller.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

/**
 * Room-Relation, die ein Abonnement zusammen mit allen zugehörigen Erinnerungsstufen lädt.
 * Abfragen mit diesem Rückgabetyp müssen im DAO immer mit `@Transaction` annotiert sein.
 */
data class SubscriptionWithReminders(
    @Embedded
    val subscription: SubscriptionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "subscription_id",
    )
    val reminders: List<ReminderOffsetEntity>,
)
