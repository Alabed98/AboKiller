package de.abokiller.data.local

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.abokiller.data.local.dao.ReminderOffsetDao
import de.abokiller.data.local.dao.SubscriptionDao
import de.abokiller.data.local.entity.ReminderOffsetEntity
import de.abokiller.data.local.entity.SubscriptionEntity
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubscriptionDaoTest {

    private lateinit var database: AboKillerDatabase
    private lateinit var subscriptionDao: SubscriptionDao
    private lateinit var reminderOffsetDao: ReminderOffsetDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AboKillerDatabase::class.java)
            .addCallback(AboKillerDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        subscriptionDao = database.subscriptionDao()
        reminderOffsetDao = database.reminderOffsetDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertReadUpdateDeleteAndCascadeOnReminders() = runBlocking {
        val subId = subscriptionDao.insert(entity(uuid = "uuid-1", name = "Netflix"))
        reminderOffsetDao.insertAll(
            listOf(
                ReminderOffsetEntity(subscriptionId = subId, daysBefore = 30),
                ReminderOffsetEntity(subscriptionId = subId, daysBefore = 14),
            ),
        )

        val loaded = subscriptionDao.getSubscriptionWithReminders(subId)
        assertNotNull(loaded)
        assertEquals("Netflix", loaded?.subscription?.name)
        assertEquals(2, loaded?.reminders?.size)

        val existingEntity = requireNotNull(loaded).subscription
        subscriptionDao.update(existingEntity.copy(name = "Netflix Premium", priceCents = 1999L))
        assertEquals(
            1999L,
            subscriptionDao.getSubscriptionWithReminders(subId)?.subscription?.priceCents,
        )

        // Löschen des Abos muss zugehörige reminder_offsets per ON DELETE CASCADE entfernen
        subscriptionDao.deleteById(subId)
        assertNull(subscriptionDao.getSubscriptionWithReminders(subId))
        assertTrue(reminderOffsetDao.getForSubscription(subId).isEmpty())
    }

    @Test
    fun enforcesUniqueConstraintsOnUuidAndSubscriptionDaysPair() = runBlocking {
        val subId = subscriptionDao.insert(entity(uuid = "unique-uuid", name = "Abo 1"))

        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                subscriptionDao.insert(entity(uuid = "unique-uuid", name = "Abo 2"))
            }
        }

        reminderOffsetDao.insertAll(listOf(ReminderOffsetEntity(subscriptionId = subId, daysBefore = 14)))
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                reminderOffsetDao.insertAll(
                    listOf(ReminderOffsetEntity(subscriptionId = subId, daysBefore = 14)),
                )
            }
        }
        Unit
    }

    @Test
    fun observeActiveSubscriptionsOrdersDeadlinesAscendingWithNullsLast() = runBlocking {
        subscriptionDao.insert(entity(uuid = "u1", name = "Ohne Termin B", deadline = null))
        subscriptionDao.insert(
            entity(uuid = "u2", name = "Später", deadline = LocalDate.of(2026, 9, 1)),
        )
        subscriptionDao.insert(
            entity(uuid = "u3", name = "Früher", deadline = LocalDate.of(2026, 6, 15)),
        )
        subscriptionDao.insert(entity(uuid = "u4", name = "Ohne Termin A", deadline = null))
        subscriptionDao.insert(
            entity(
                uuid = "u5",
                name = "Gekündigt",
                deadline = LocalDate.of(2026, 6, 1),
                status = SubscriptionStatus.CANCELLED,
            ),
        )

        val active = subscriptionDao.observeActiveSubscriptions().first()

        assertEquals(
            listOf("Früher", "Später", "Ohne Termin A", "Ohne Termin B"),
            active.map { it.name },
        )
    }

    @Test
    fun getAllSchedulableRemindersReturnsOnlyActiveWithDeadlineAndEnabledOffsets() = runBlocking {
        val activeId = subscriptionDao.insert(
            entity(uuid = "a1", name = "Aktiv", deadline = LocalDate.of(2026, 8, 1)),
        )
        val noDeadlineId = subscriptionDao.insert(
            entity(uuid = "a2", name = "Ohne Termin", deadline = null),
        )
        val pausedId = subscriptionDao.insert(
            entity(
                uuid = "a3",
                name = "Pausiert",
                deadline = LocalDate.of(2026, 7, 1),
                status = SubscriptionStatus.PAUSED,
            ),
        )

        reminderOffsetDao.insertAll(
            listOf(
                ReminderOffsetEntity(subscriptionId = activeId, daysBefore = 30, isEnabled = true),
                ReminderOffsetEntity(subscriptionId = activeId, daysBefore = 14, isEnabled = false),
                ReminderOffsetEntity(subscriptionId = noDeadlineId, daysBefore = 30, isEnabled = true),
                ReminderOffsetEntity(subscriptionId = pausedId, daysBefore = 30, isEnabled = true),
            ),
        )

        val schedulable = reminderOffsetDao.getAllSchedulableReminders()

        assertEquals(1, schedulable.size)
        assertEquals(activeId, schedulable.first().subscriptionId)
        assertEquals(30, schedulable.first().daysBefore)
    }

    private fun entity(
        uuid: String,
        name: String,
        deadline: LocalDate? = LocalDate.of(2026, 8, 1),
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    ) = SubscriptionEntity(
        uuid = uuid,
        name = name,
        category = SubscriptionCategory.STREAMING,
        priceCents = 1299L,
        billingInterval = BillingInterval.MONTHLY,
        status = status,
        cancellationDeadline = deadline,
        createdAt = Instant.parse("2026-01-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T10:00:00Z"),
    )
}
