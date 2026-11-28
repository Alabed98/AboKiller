package de.abokiller.notifications

/**
 * Zentrale Konstanten für lokale Android-Benachrichtigungen und Alarm-Planung.
 */
object ReminderConstants {
    const val CHANNEL_ID_DEADLINES: String = "deadline_reminders"
    const val ACTION_FIRE_REMINDER: String = "de.abocheck.action.FIRE_REMINDER"
    const val EXTRA_SUBSCRIPTION_ID: String = "extra_subscription_id"
    const val EXTRA_DAYS_BEFORE: String = "extra_days_before"

    /**
     * Planungshorizont für AlarmManager-Alarme. Weiter in der Zukunft liegende Termine
     * werden durch den täglichen Self-Heal-Worker automatisch nachgeplant.
     */
    const val SCHEDULING_HORIZON_DAYS: Long = 180L

    /**
     * Sicherheitsgrenze deutlich unterhalb des Android-Systemlimits von 500 parallelen Alarmen.
     */
    const val MAX_SCHEDULED_ALARMS: Int = 200

    /**
     * Feste Notification-ID für die Test-Erinnerung (kollisionsfrei, da [ReminderIdGenerator] >= 1024 liefert).
     */
    const val TEST_NOTIFICATION_ID: Int = 1
}
