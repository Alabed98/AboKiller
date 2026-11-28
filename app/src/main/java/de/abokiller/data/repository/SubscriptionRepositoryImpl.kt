package de.abokiller.data.repository

import androidx.room.withTransaction
import de.abokiller.data.export.BackupImportMode
import de.abokiller.data.export.BackupImportResult
import de.abokiller.data.local.AboKillerDatabase
import de.abokiller.data.local.dao.ReminderOffsetDao
import de.abokiller.data.local.dao.SubscriptionDao
import de.abokiller.data.local.entity.ReminderOffsetEntity
import de.abokiller.di.IoDispatcher
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.repository.SubscriptionRepository
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Lokale Room-Implementierung des [SubscriptionRepository].
 * Alle Schreiboperationen mit `reminder_offsets` laufen transaktional und diff-basiert,
 * um stabile Reminder-IDs zu erhalten.
 */
@Singleton
class SubscriptionRepositoryImpl @Inject constructor(
    private val database: AboKillerDatabase,
    private val subscriptionDao: SubscriptionDao,
    private val reminderOffsetDao: ReminderOffsetDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : SubscriptionRepository {

    override fun observeAll(): Flow<List<Subscription>> = combine(
        subscriptionDao.observeActiveSubscriptionsWithReminders(),
        subscriptionDao.observeByStatuses(INACTIVE_STATUSES),
    ) { activeWithReminders, inactiveEntities ->
        buildList(activeWithReminders.size + inactiveEntities.size) {
            activeWithReminders.forEach { add(it.toDomain()) }
            inactiveEntities.forEach { add(SubscriptionMapper.toDomain(it, emptyList())) }
        }
    }.distinctUntilChanged()

    override fun observeByStatus(status: SubscriptionStatus): Flow<List<Subscription>> =
        if (status == SubscriptionStatus.ACTIVE) {
            observeActive()
        } else {
            subscriptionDao.observeByStatuses(listOf(status))
                .map { entities -> entities.map { SubscriptionMapper.toDomain(it, emptyList()) } }
                .distinctUntilChanged()
        }

    override fun observeActive(): Flow<List<Subscription>> =
        subscriptionDao.observeActiveSubscriptionsWithReminders()
            .map { list -> list.map { it.toDomain() } }
            .distinctUntilChanged()

    override fun observeById(id: Long): Flow<Subscription?> =
        subscriptionDao.observeSubscriptionWithReminders(id)
            .map { it?.toDomain() }
            .distinctUntilChanged()

    override suspend fun getById(id: Long): Subscription? = withContext(ioDispatcher) {
        subscriptionDao.getSubscriptionWithReminders(id)?.toDomain()
    }

    override suspend fun getAll(): List<Subscription> = withContext(ioDispatcher) {
        subscriptionDao.getAllSubscriptionsWithReminders().map { it.toDomain() }
    }

    override suspend fun getAllActive(): List<Subscription> = withContext(ioDispatcher) {
        subscriptionDao.getAllSubscriptionsWithReminders()
            .asSequence()
            .filter { it.subscription.status == SubscriptionStatus.ACTIVE }
            .map { it.toDomain() }
            .toList()
    }

    override suspend fun upsert(subscription: Subscription): Long = withContext(ioDispatcher) {
        val resolvedUuid = subscription.uuid.ifBlank { UUID.randomUUID().toString() }
        val normalizedDays = subscription.reminderDaysBefore
            .asSequence()
            .filter { it >= 0 }
            .distinct()
            .sortedDescending()
            .toList()

        database.withTransaction {
            val entity = SubscriptionMapper.toEntity(subscription, resolvedUuid)
            if (subscription.id == 0L) {
                val insertedId = subscriptionDao.insert(entity)
                if (normalizedDays.isNotEmpty()) {
                    reminderOffsetDao.insertAll(
                        normalizedDays.map { daysBefore ->
                            ReminderOffsetEntity(
                                subscriptionId = insertedId,
                                daysBefore = daysBefore,
                                isEnabled = true,
                            )
                        },
                    )
                }
                insertedId
            } else {
                subscriptionDao.update(entity)
                syncReminderOffsetsDiff(
                    subscriptionId = subscription.id,
                    desiredDays = normalizedDays,
                )
                subscription.id
            }
        }
    }

    override suspend fun importSubscriptions(
        subscriptions: List<Subscription>,
        mode: BackupImportMode,
    ): BackupImportResult = withContext(ioDispatcher) {
        val result = database.withTransaction {
            val existingUuids = when (mode) {
                BackupImportMode.MERGE -> subscriptionDao.getAllUuids().mapTo(HashSet()) { it.lowercase() }
                BackupImportMode.REPLACE -> {
                    subscriptionDao.deleteAllSubscriptions()
                    emptySet()
                }
            }

            var added = 0
            var skipped = 0

            for (subscription in subscriptions) {
                val resolvedUuid = subscription.uuid.ifBlank { UUID.randomUUID().toString() }.lowercase()
                if (mode == BackupImportMode.MERGE && resolvedUuid in existingUuids) {
                    skipped++
                    continue
                }

                val entity = SubscriptionMapper.toEntity(
                    subscription = subscription.copy(id = 0L),
                    resolvedUuid = resolvedUuid,
                )
                val insertedId = subscriptionDao.insert(entity)
                val normalizedDays = subscription.reminderDaysBefore
                    .asSequence()
                    .filter { it >= 0 }
                    .distinct()
                    .sortedDescending()
                    .toList()
                if (normalizedDays.isNotEmpty()) {
                    reminderOffsetDao.insertAll(
                        normalizedDays.map { daysBefore ->
                            ReminderOffsetEntity(
                                subscriptionId = insertedId,
                                daysBefore = daysBefore,
                                isEnabled = true,
                            )
                        },
                    )
                }
                added++
            }

            BackupImportResult(
                addedCount = added,
                skippedCount = skipped,
                mode = mode,
            )
        }

        // Nach vollständigem Ersetzen (REPLACE) erst strikt außerhalb der Transaktion
        // WAL-Checkpoint + VACUUM ausführen, um gelöschte Alt-Daten physisch zu entfernen.
        if (mode == BackupImportMode.REPLACE) {
            database.checkpointAndVacuum()
        }

        result
    }

    override suspend fun updateStatus(
        id: Long,
        status: SubscriptionStatus,
        changedAt: Instant,
    ) {
        withContext(ioDispatcher) {
            subscriptionDao.updateStatus(
                id = id,
                status = status,
                statusChangedAt = changedAt,
                updatedAt = changedAt,
            )
        }
    }

    override suspend fun deleteById(id: Long) {
        withContext(ioDispatcher) {
            subscriptionDao.deleteById(id)
        }
    }

    override suspend fun deleteAll() {
        withContext(ioDispatcher) {
            subscriptionDao.deleteAllSubscriptions()
            database.checkpointAndVacuum()
        }
    }

    /**
     * Diff-basiertes Update für `reminder_offsets`, sodass unveränderte Erinnerungsstufen
     * ihre bestehende Zeilen-ID und ihren `lastFiredForDeadline`-Zustand behalten.
     */
    private suspend fun syncReminderOffsetsDiff(
        subscriptionId: Long,
        desiredDays: List<Int>,
    ) {
        val existing = reminderOffsetDao.getForSubscription(subscriptionId)
        val desiredSet = desiredDays.toSet()

        val idsToDelete = existing
            .filter { it.daysBefore !in desiredSet }
            .map { it.id }
        if (idsToDelete.isNotEmpty()) {
            reminderOffsetDao.deleteByIds(idsToDelete)
        }

        existing
            .filter { it.daysBefore in desiredSet && !it.isEnabled }
            .forEach { disabled ->
                reminderOffsetDao.update(disabled.copy(isEnabled = true))
            }

        val existingDays = existing.map { it.daysBefore }.toSet()
        val toInsert = desiredDays
            .filter { it !in existingDays }
            .map { daysBefore ->
                ReminderOffsetEntity(
                    subscriptionId = subscriptionId,
                    daysBefore = daysBefore,
                    isEnabled = true,
                )
            }
        if (toInsert.isNotEmpty()) {
            reminderOffsetDao.insertAll(toInsert)
        }
    }

    private companion object {
        val INACTIVE_STATUSES: List<SubscriptionStatus> =
            SubscriptionStatus.entries.filter { it != SubscriptionStatus.ACTIVE }
    }
}
