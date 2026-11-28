package de.abokiller.domain.repository

import de.abokiller.data.export.BackupImportMode
import de.abokiller.data.export.BackupImportResult
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Domänen-Port für den lokalen Zugriff auf gespeicherte Abonnements.
 */
interface SubscriptionRepository {
    fun observeAll(): Flow<List<Subscription>>
    fun observeByStatus(status: SubscriptionStatus): Flow<List<Subscription>>
    fun observeActive(): Flow<List<Subscription>>
    fun observeById(id: Long): Flow<Subscription?>
    suspend fun getById(id: Long): Subscription?
    suspend fun getAll(): List<Subscription>
    suspend fun getAllActive(): List<Subscription>
    suspend fun upsert(subscription: Subscription): Long
    suspend fun importSubscriptions(
        subscriptions: List<Subscription>,
        mode: BackupImportMode,
    ): BackupImportResult

    suspend fun updateStatus(id: Long, status: SubscriptionStatus, changedAt: Instant)
    suspend fun deleteById(id: Long)
    suspend fun deleteAll()
}
