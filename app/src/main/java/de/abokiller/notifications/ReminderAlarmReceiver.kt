package de.abokiller.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import de.abokiller.data.local.dao.ReminderOffsetDao
import de.abokiller.data.local.dao.SubscriptionDao
import de.abokiller.di.IoDispatcher
import de.abokiller.domain.model.SubscriptionStatus
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Empfängt ausgelöste lokale Alarme (`exported = false`) und prüft vor dem Anzeigen
 * stets den aktuellen Datenbankzustand, um veraltete oder doppelte Erinnerungen auszuschließen.
 */
@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var subscriptionDao: SubscriptionDao

    @Inject
    lateinit var reminderOffsetDao: ReminderOffsetDao

    @Inject
    lateinit var notificationPublisher: NotificationPublisher

    @Inject
    @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ReminderConstants.ACTION_FIRE_REMINDER) return

        val subscriptionId = intent.getLongExtra(ReminderConstants.EXTRA_SUBSCRIPTION_ID, -1L)
        val daysBefore = intent.getIntExtra(ReminderConstants.EXTRA_DAYS_BEFORE, -1)
        if (subscriptionId <= 0L || daysBefore < 0) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            try {
                val withReminders = subscriptionDao.getSubscriptionWithReminders(subscriptionId)
                    ?: return@launch

                val subscription = withReminders.subscription
                if (subscription.status != SubscriptionStatus.ACTIVE) return@launch

                val deadline = subscription.cancellationDeadline ?: return@launch
                val offset = withReminders.reminders.firstOrNull {
                    it.daysBefore == daysBefore && it.isEnabled
                } ?: return@launch

                if (offset.lastFiredForDeadline == deadline) return@launch

                val displayed = notificationPublisher.showDeadlineReminder(
                    subscriptionId = subscriptionId,
                    subscriptionName = subscription.name,
                    deadline = deadline,
                    daysBefore = daysBefore,
                )
                if (displayed) {
                    reminderOffsetDao.markFiredForDeadline(
                        subscriptionId = subscriptionId,
                        daysBefore = daysBefore,
                        deadline = deadline,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
