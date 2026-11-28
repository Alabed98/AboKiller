package de.abokiller

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import de.abokiller.notifications.NotificationChannels
import de.abokiller.notifications.RescheduleAllRemindersWorker
import de.abokiller.update.AppUpdateManager
import javax.inject.Inject

/**
 * Zentrale Android-Application-Klasse für Hilt, WorkManager-Konfiguration,
 * Notification Channels, periodischen Self-Heal-Worker sowie Bereinigung alter APK-Updates.
 */
@HiltAndroidApp
class AboKillerApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var appUpdateManager: AppUpdateManager

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        RescheduleAllRemindersWorker.enqueuePeriodicSelfHeal(this)
        appUpdateManager.cleanupStaleUpdates()
    }
}
