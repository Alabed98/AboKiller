package de.abokiller.domain.repository

import de.abokiller.domain.model.Subscription

/**
 * Domänen-Port für die idempotente Planung und Stornierung lokaler Benachrichtigungen.
 */
interface ReminderScheduler {
    suspend fun scheduleForSubscription(
        subscription: Subscription,
        defaultReminderHour: Int,
        defaultReminderMinute: Int,
    )

    suspend fun cancelForSubscription(subscriptionId: Long)

    suspend fun cancelAll()

    suspend fun rescheduleAll(
        subscriptions: List<Subscription>,
        defaultReminderHour: Int,
        defaultReminderMinute: Int,
    )
}
