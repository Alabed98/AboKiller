package de.abokiller.di

import android.app.AlarmManager
import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.abokiller.domain.repository.ReminderScheduler
import de.abokiller.notifications.AndroidReminderScheduler
import javax.inject.Singleton

/**
 * Bindet den lokalen Erinnerungsplaner und stellt den Android-Systemdienst [AlarmManager] bereit.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationModule {

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(
        impl: AndroidReminderScheduler,
    ): ReminderScheduler

    companion object {
        @Provides
        @Singleton
        fun provideAlarmManager(
            @ApplicationContext context: Context,
        ): AlarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java)) {
            "AlarmManager-Systemdienst ist auf diesem Gerät nicht verfügbar."
        }
    }
}
