package de.abokiller.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.abokiller.data.export.BackupImportMode
import de.abokiller.data.local.AboKillerDatabase
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubscriptionRepositoryImportTest {

    private lateinit var dbName: String
    private lateinit var database: AboKillerDatabase
    private lateinit var repository: SubscriptionRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        dbName = "test_import_${UUID.randomUUID()}.db"
        database = Room.databaseBuilder(context, AboKillerDatabase::class.java, dbName)
            .addCallback(AboKillerDatabase.createIntegrityCallback())
            .build()
        repository = SubscriptionRepositoryImpl(
            database = database,
            subscriptionDao = database.subscriptionDao(),
            reminderOffsetDao = database.reminderOffsetDao(),
            ioDispatcher = Dispatchers.IO,
        )
    }

    @After
    fun tearDown() {
        database.close()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(dbName)
    }

    @Test
    fun replaceImportReplacesAllDataAndRunsCheckpointAndVacuumOutsideTransaction() = runBlocking {
        repository.upsert(sampleSubscription(uuid = "old-uuid-1", name = "Altes Abo"))
        repository.upsert(sampleSubscription(uuid = "old-uuid-2", name = "Zweites Altes Abo"))

        val importResult = repository.importSubscriptions(
            subscriptions = listOf(
                sampleSubscription(
                    uuid = "new-uuid-1",
                    name = "Neues Abo",
                    reminderDays = listOf(14, 3),
                ),
            ),
            mode = BackupImportMode.REPLACE,
        )

        assertFalse(database.inTransaction())
        assertEquals(1, importResult.addedCount)
        assertEquals(0, importResult.skippedCount)
        assertEquals(BackupImportMode.REPLACE, importResult.mode)

        val stored = repository.getAll()
        assertEquals(1, stored.size)
        assertEquals("new-uuid-1", stored.first().uuid)
        assertEquals("Neues Abo", stored.first().name)
        assertEquals(listOf(14, 3), stored.first().reminderDaysBefore)
    }

    @Test
    fun mergeImportSkipsExistingUuidsAndAddsNewOnes() = runBlocking {
        repository.upsert(sampleSubscription(uuid = "shared-uuid", name = "Bestand"))

        val importResult = repository.importSubscriptions(
            subscriptions = listOf(
                sampleSubscription(uuid = "SHARED-UUID", name = "Duplikat"),
                sampleSubscription(uuid = "fresh-uuid", name = "Neu"),
            ),
            mode = BackupImportMode.MERGE,
        )

        assertFalse(database.inTransaction())
        assertEquals(1, importResult.addedCount)
        assertEquals(1, importResult.skippedCount)
        assertEquals(BackupImportMode.MERGE, importResult.mode)

        val names = repository.getAll().map { it.name }.toSet()
        assertEquals(setOf("Bestand", "Neu"), names)
    }

    private fun sampleSubscription(
        uuid: String,
        name: String,
        reminderDays: List<Int> = listOf(30, 14, 3),
    ) = Subscription(
        uuid = uuid,
        name = name,
        category = SubscriptionCategory.STREAMING,
        priceCents = 1299L,
        billingInterval = BillingInterval.MONTHLY,
        status = SubscriptionStatus.ACTIVE,
        cancellationDeadline = LocalDate.of(2026, 12, 1),
        reminderDaysBefore = reminderDays,
        createdAt = Instant.parse("2026-01-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T10:00:00Z"),
    )
}
