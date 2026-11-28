package de.abokiller.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import de.abokiller.domain.repository.UpdateCacheCleaner
import de.abokiller.update.AppUpdateManager
import de.abokiller.update.UpdateController
import javax.inject.Singleton

/**
 * Bindet die Update-Ports an den zentralen [AppUpdateManager].
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class UpdateModule {

    @Binds
    @Singleton
    abstract fun bindUpdateCacheCleaner(
        impl: AppUpdateManager,
    ): UpdateCacheCleaner

    @Binds
    @Singleton
    abstract fun bindUpdateController(
        impl: AppUpdateManager,
    ): UpdateController
}
