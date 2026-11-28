package de.abokiller.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import de.abokiller.R

/**
 * Initialisiert die benötigten Android Notification Channels idempotent beim App-Start.
 */
object NotificationChannels {

    fun ensureCreated(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            ReminderConstants.CHANNEL_ID_DEADLINES,
            context.getString(R.string.notification_channel_deadlines_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_deadlines_description)
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }
}
