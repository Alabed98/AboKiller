package de.abokiller.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import de.abokiller.data.local.dao.ReminderOffsetDao
import de.abokiller.data.local.dao.SubscriptionDao
import de.abokiller.data.local.entity.SchedulableReminderTuple
import de.abokiller.di.IoDispatcher
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.domain.usecase.ComputeReminderTriggersUseCase
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Play-Store-konformer lokaler Alarmplaner auf Basis von [AlarmManager.setAndAllowWhileIdle].
 * Verwendet bewusst keine `SCHEDULE_EXACT_ALARM`- oder `USE_EXACT_ALARM`-Berechtigungen.
 * Alle Planungen laufen idempotent (Cancel -> Reschedule) innerhalb eines 180-Tage-Horizonts
 * und einer Obergrenze von 200 gleichzeitig aktiven Alarmen.
 */
@Singleton
class AndroidReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmManager: AlarmManager,
    private val subscriptionDao: SubscriptionDao,
    private val reminderOffsetDao: ReminderOffsetDao,
    private val computeReminderTriggersUseCase: ComputeReminderTriggersUseCase,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ReminderScheduler {

    override suspend fun scheduleForSubscription(
        subscription: Subscription,
        defaultReminderHour: Int,
        defaultReminderMinute: Int,
    ) = withContext(ioDispatcher) {
        if (subscription.id <= 0L) return@withContext

        cancelForSubscriptionInternal(subscription.id)

        val deadline = subscription.cancellationDeadline ?: return@withContext
        if (!subscription.status.isActiveForCostsAndReminders) return@withContext

        val alreadyFiredDays = reminderOffsetDao.getForSubscription(subscription.id)
            .asSequence()
            .filter { it.lastFiredForDeadline == deadline }
            .map { it.daysBefore }
            .toSet()

        val horizonCutoff = clock.instant()
            .plus(ReminderConstants.SCHEDULING_HORIZON_DAYS, ChronoUnit.DAYS)

        val triggers = computeReminderTriggersUseCase(
            subscription = subscription,
            defaultReminderHour = defaultReminderHour,
            defaultReminderMinute = defaultReminderMinute,
        ).filter { trigger ->
            trigger.daysBefore !in alreadyFiredDays && !trigger.triggerAt.isAfter(horizonCutoff)
        }

        for (trigger in triggers) {
            scheduleSingleAlarm(
                subscriptionId = subscription.id,
                daysBefore = trigger.daysBefore,
                triggerAtMillis = trigger.triggerAt.toEpochMilli(),
            )
        }
    }

    override suspend fun cancelForSubscription(subscriptionId: Long) = withContext(ioDispatcher) {
        if (subscriptionId <= 0L) return@withContext
        cancelForSubscriptionInternal(subscriptionId)
    }

    override suspend fun cancelAll() = withContext(ioDispatcher) {
        val allSubscriptions = subscriptionDao.getAllSubscriptionsWithReminders()
        for (item in allSubscriptions) {
            val daysToCancel = (item.reminders.map { it.daysBefore } + FALLBACK_CANCEL_OFFSETS).distinct()
            for (daysBefore in daysToCancel) {
                cancelSingleAlarm(item.subscription.id, daysBefore)
            }
        }
        runCatching {
            WorkManager.getInstance(context).cancelAllWork().result.get()
        }
        NotificationManagerCompat.from(context).cancelAll()
    }

    override suspend fun rescheduleAll(
        subscriptions: List<Subscription>,
        defaultReminderHour: Int,
        defaultReminderMinute: Int,
    ) = withContext(ioDispatcher) {
        val subscriptionIdsToClear = buildSet {
            subscriptions.forEach { if (it.id > 0L) add(it.id) }
            subscriptionDao.getAllSubscriptionsWithReminders().forEach { add(it.subscription.id) }
        }
        for (id in subscriptionIdsToClear) {
            cancelForSubscriptionInternal(id)
        }

        val horizonCutoff = clock.instant()
            .plus(ReminderConstants.SCHEDULING_HORIZON_DAYS, ChronoUnit.DAYS)

        val candidates = buildList {
            for (sub in subscriptions) {
                val deadline = sub.cancellationDeadline ?: continue
                if (sub.id <= 0L || !sub.status.isActiveForCostsAndReminders) continue

                val alreadyFiredDays = reminderOffsetDao.getForSubscription(sub.id)
                    .asSequence()
                    .filter { it.lastFiredForDeadline == deadline }
                    .map { it.daysBefore }
                    .toSet()

                computeReminderTriggersUseCase(
                    subscription = sub,
                    defaultReminderHour = defaultReminderHour,
                    defaultReminderMinute = defaultReminderMinute,
                )
                    .filter { it.daysBefore !in alreadyFiredDays && !it.triggerAt.isAfter(horizonCutoff) }
                    .forEach(::add)
            }
        }
            .sortedBy { it.triggerAt }
            .take(ReminderConstants.MAX_SCHEDULED_ALARMS)

        for (trigger in candidates) {
            scheduleSingleAlarm(
                subscriptionId = trigger.subscriptionId,
                daysBefore = trigger.daysBefore,
                triggerAtMillis = trigger.triggerAt.toEpochMilli(),
            )
        }
    }

    /**
     * Effizientes Neuplanen direkt aus der 1-Query-Join-Projektion (für Boot-, Zeitzonen-
     * und Self-Heal-Worker).
     */
    suspend fun rescheduleFromTuples(
        tuples: List<SchedulableReminderTuple>,
        defaultReminderHour: Int,
        defaultReminderMinute: Int,
    ) = withContext(ioDispatcher) {
        val existingSubscriptions = subscriptionDao.getAllSubscriptionsWithReminders()
        for (item in existingSubscriptions) {
            val daysToCancel = (item.reminders.map { it.daysBefore } + FALLBACK_CANCEL_OFFSETS).distinct()
            for (daysBefore in daysToCancel) {
                cancelSingleAlarm(item.subscription.id, daysBefore)
            }
        }

        val now = clock.instant()
        val horizonCutoff = now.plus(ReminderConstants.SCHEDULING_HORIZON_DAYS, ChronoUnit.DAYS)
        val zoneId = clock.zone

        val scheduledCandidates = tuples
            .asSequence()
            .filter { tuple ->
                tuple.subscriptionId > 0L &&
                    tuple.daysBefore in ReminderIdGenerator.MIN_DAYS_BEFORE..ReminderIdGenerator.MAX_DAYS_BEFORE &&
                    tuple.lastFiredForDeadline != tuple.cancellationDeadline
            }
            .mapNotNull { tuple ->
                val hour = (tuple.reminderHour ?: defaultReminderHour).coerceIn(0, 23)
                val minute = (tuple.reminderMinute ?: defaultReminderMinute).coerceIn(0, 59)
                val triggerDate = tuple.cancellationDeadline.minusDays(tuple.daysBefore.toLong())
                val triggerAt = ZonedDateTime.of(
                    triggerDate,
                    LocalTime.of(hour, minute),
                    zoneId,
                ).toInstant()

                if (triggerAt.isAfter(now) && !triggerAt.isAfter(horizonCutoff)) {
                    ScheduledCandidate(
                        subscriptionId = tuple.subscriptionId,
                        daysBefore = tuple.daysBefore,
                        triggerAt = triggerAt,
                    )
                } else {
                    null
                }
            }
            .sortedBy { it.triggerAt }
            .take(ReminderConstants.MAX_SCHEDULED_ALARMS)
            .toList()

        for (candidate in scheduledCandidates) {
            scheduleSingleAlarm(
                subscriptionId = candidate.subscriptionId,
                daysBefore = candidate.daysBefore,
                triggerAtMillis = candidate.triggerAt.toEpochMilli(),
            )
        }
    }

    private suspend fun cancelForSubscriptionInternal(subscriptionId: Long) {
        val storedDays = reminderOffsetDao.getForSubscription(subscriptionId).map { it.daysBefore }
        val daysToCancel = (storedDays + FALLBACK_CANCEL_OFFSETS).distinct()
        for (daysBefore in daysToCancel) {
            cancelSingleAlarm(subscriptionId, daysBefore)
        }
    }

    private fun scheduleSingleAlarm(
        subscriptionId: Long,
        daysBefore: Int,
        triggerAtMillis: Long,
    ) {
        val pendingIntent = buildAlarmPendingIntent(
            subscriptionId = subscriptionId,
            daysBefore = daysBefore,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
    }

    private fun cancelSingleAlarm(subscriptionId: Long, daysBefore: Int) {
        if (subscriptionId !in ReminderIdGenerator.MIN_SUBSCRIPTION_ID..ReminderIdGenerator.MAX_SUBSCRIPTION_ID) {
            return
        }
        if (daysBefore !in ReminderIdGenerator.MIN_DAYS_BEFORE..ReminderIdGenerator.MAX_DAYS_BEFORE) {
            return
        }
        val existingPendingIntent = buildAlarmPendingIntent(
            subscriptionId = subscriptionId,
            daysBefore = daysBefore,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return

        alarmManager.cancel(existingPendingIntent)
        existingPendingIntent.cancel()
    }

    private fun buildAlarmPendingIntent(
        subscriptionId: Long,
        daysBefore: Int,
        flags: Int,
    ): PendingIntent? {
        val requestCode = ReminderIdGenerator.requestCode(subscriptionId, daysBefore)
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderConstants.ACTION_FIRE_REMINDER
            data = Uri.parse("abocheck://alarm/$subscriptionId/$daysBefore")
            putExtra(ReminderConstants.EXTRA_SUBSCRIPTION_ID, subscriptionId)
            putExtra(ReminderConstants.EXTRA_DAYS_BEFORE, daysBefore)
        }
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }

    private data class ScheduledCandidate(
        val subscriptionId: Long,
        val daysBefore: Int,
        val triggerAt: Instant,
    )

    private companion object {
        val FALLBACK_CANCEL_OFFSETS: List<Int> = listOf(30, 14, 7, 3, 1, 0)
    }
}
