package de.abokiller.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import de.abokiller.data.local.dao.ReminderOffsetDao
import de.abokiller.domain.repository.UserPreferencesRepository
import java.util.concurrent.TimeUnit

/**
 * Plant alle anstehenden Erinnerungen asynchron und idempotent über eine kompakte
 * 1-Query-Join-Abfrage neu (nach Boot, Zeitzonenwechsel, App-Update oder periodischem Self-Heal).
 */
@HiltWorker
class RescheduleAllRemindersWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val reminderOffsetDao: ReminderOffsetDao,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: AndroidReminderScheduler,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = userPreferencesRepository.getPreferences()
        val schedulable = reminderOffsetDao.getAllSchedulableReminders()
        reminderScheduler.rescheduleFromTuples(
            tuples = schedulable,
            defaultReminderHour = prefs.defaultReminderHour,
            defaultReminderMinute = prefs.defaultReminderMinute,
        )
        return Result.success()
    }

    companion object {
        const val UNIQUE_IMMEDIATE_WORK_NAME: String = "abokiller_reschedule_immediate"
        const val UNIQUE_PERIODIC_WORK_NAME: String = "abokiller_reschedule_periodic"

        fun enqueueImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<RescheduleAllRemindersWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun enqueuePeriodicSelfHeal(context: Context) {
            val request = PeriodicWorkRequestBuilder<RescheduleAllRemindersWorker>(
                24L,
                TimeUnit.HOURS,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
