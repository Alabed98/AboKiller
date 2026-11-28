package de.abokiller.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import de.abokiller.MainActivity
import de.abokiller.R
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Erstellt und zeigt datenschutzfreundliche lokale Kündigungserinnerungen an.
 * Auf dem Sperrbildschirm wird ausschließlich eine neutrale `publicVersion` angezeigt.
 */
@Singleton
class NotificationPublisher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) {
    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Zeigt eine lokale Erinnerung für die gegebene Kündigungsfrist an.
     * Gibt `true` zurück, wenn die Benachrichtigung an das Android-System übergeben wurde.
     */
    @SuppressLint("MissingPermission")
    fun showDeadlineReminder(
        subscriptionId: Long,
        subscriptionName: String,
        deadline: LocalDate,
        daysBefore: Int,
    ): Boolean {
        if (!canPostNotifications()) return false

        NotificationChannels.ensureCreated(context)

        val today = LocalDate.now(clock)
        val daysRemaining = ChronoUnit.DAYS.between(today, deadline).coerceAtLeast(0L)
        val formattedDate = deadline.format(GERMAN_DATE_FORMATTER)

        val title = if (daysRemaining == 0L) {
            context.getString(R.string.notification_title_today, subscriptionName)
        } else {
            context.getString(R.string.notification_title_upcoming, subscriptionName)
        }

        val shortBody = when (daysRemaining) {
            0L -> context.getString(R.string.notification_body_today, formattedDate)
            1L -> context.getString(R.string.notification_body_tomorrow, formattedDate)
            else -> context.getString(R.string.notification_body_days, formattedDate, daysRemaining)
        }

        val bigTextBody = context.getString(R.string.notification_big_text_disclaimer, shortBody)
        val notificationId = ReminderIdGenerator.requestCode(subscriptionId, daysBefore)

        val detailIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ReminderConstants.EXTRA_SUBSCRIPTION_ID, subscriptionId)
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            detailIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // Neutrale Sperrbildschirm-Fassung ohne Abo-Name oder Finanzdetails
        val publicNotification = NotificationCompat.Builder(
            context,
            ReminderConstants.CHANNEL_ID_DEADLINES,
        )
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(context.getString(R.string.notification_public_title))
            .setContentText(context.getString(R.string.notification_public_body))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val notification = NotificationCompat.Builder(
            context,
            ReminderConstants.CHANNEL_ID_DEADLINES,
        )
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigTextBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Sendet sofort eine statische Beispiel-Benachrichtigung über den Erinnerungskanal,
     * damit Nutzer prüfen können, ob Benachrichtigungen auf ihrem Gerät zuverlässig ankommen.
     */
    @SuppressLint("MissingPermission")
    fun showTestReminder(): Boolean {
        if (!canPostNotifications()) return false

        NotificationChannels.ensureCreated(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            ReminderConstants.TEST_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val publicNotification = NotificationCompat.Builder(
            context,
            ReminderConstants.CHANNEL_ID_DEADLINES,
        )
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(context.getString(R.string.notification_public_title))
            .setContentText(context.getString(R.string.notification_public_body))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val title = context.getString(R.string.notification_test_title)
        val body = context.getString(R.string.notification_test_body)

        val notification = NotificationCompat.Builder(
            context,
            ReminderConstants.CHANNEL_ID_DEADLINES,
        )
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context)
                .notify(ReminderConstants.TEST_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private companion object {
        val GERMAN_DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY)
    }
}
