package de.abokiller.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import de.abokiller.data.repository.SubscriptionRepositoryImpl
import de.abokiller.data.repository.UserPreferencesRepositoryImpl
import de.abokiller.domain.repository.SubscriptionRepository
import de.abokiller.domain.repository.UserPreferencesRepository
import javax.inject.Singleton

/**
 * Bindet die Domänen-Repository-Interfaces an ihre lokalen Implementierungen.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSubscriptionRepository(
        impl: SubscriptionRepositoryImpl,
    ): SubscriptionRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: UserPreferencesRepositoryImpl,
    ): UserPreferencesRepository
}
