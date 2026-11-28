package de.abokiller.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.abokiller.data.local.AboKillerDatabase
import de.abokiller.data.local.dao.ReminderOffsetDao
import de.abokiller.data.local.dao.SubscriptionDao
import de.abokiller.data.local.preferences.UserPreferencesDataStore
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Stellt die lokale Room-Datenbank, DAOs sowie DataStore zentral bereit.
 * Der Datenbank-Builder ist bewusst an einem Ort gekapselt, um spätere Erweiterungen
 * (z. B. optionale Verschlüsselung über eine SupportSQLiteOpenHelper.Factory) vorzubereiten.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): AboKillerDatabase = Room.databaseBuilder(
        context,
        AboKillerDatabase::class.java,
        AboKillerDatabase.DATABASE_NAME,
    )
        .addCallback(AboKillerDatabase.createIntegrityCallback())
        .addMigrations(*AboKillerDatabase.ALL_MIGRATIONS)
        .build()

    @Provides
    fun provideSubscriptionDao(database: AboKillerDatabase): SubscriptionDao =
        database.subscriptionDao()

    @Provides
    fun provideReminderOffsetDao(database: AboKillerDatabase): ReminderOffsetDao =
        database.reminderOffsetDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler(
            produceNewData = { emptyPreferences() },
        ),
        scope = CoroutineScope(ioDispatcher + SupervisorJob()),
        produceFile = {
            context.preferencesDataStoreFile(UserPreferencesDataStore.PREFERENCES_NAME)
        },
    )
}
