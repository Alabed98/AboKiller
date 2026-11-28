package de.abokiller.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentierter Room-Migrations-Test für den verlustfreien Übergang von Schema v1 auf v2
 * (Probeabo-Modus `is_trial` sowie optionale Kündigungsdaten `customer_number` & `cancellation_email`).
 */
@RunWith(AndroidJUnit4::class)
class Migration1To2Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AboKillerDatabase::class.java,
    )

    @Test
    fun migrate1To2_preservesExistingSubscriptionAndReminders_andSupportsNewV2Columns() {
        val createdAt = 1_760_000_000_000L
        val updatedAt = 1_760_000_100_000L

        // 1. v1-Datenbank anlegen und reales Bestands-Abo samt Erinnerungen einfügen
        helper.createDatabase(TEST_DB_NAME, 1).apply {
            execSQL(
                """
                INSERT INTO subscriptions (
                    id, uuid, name, provider, category, price_cents, currency_code,
                    billing_interval, status, cancellation_deadline, auto_renew,
                    created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any>(
                    1L,
                    "11111111-1111-4111-8111-111111111111",
                    "Netflix Standard",
                    "Netflix",
                    "STREAMING",
                    1399L,
                    "EUR",
                    "MONTHLY",
                    "ACTIVE",
                    "2026-12-15",
                    1,
                    createdAt,
                    updatedAt,
                ),
            )
            execSQL(
                """
                INSERT INTO reminder_offsets (
                    subscription_id, days_before, is_enabled, last_fired_for_deadline
                ) VALUES (?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(1L, 30, 1, null),
            )
            execSQL(
                """
                INSERT INTO reminder_offsets (
                    subscription_id, days_before, is_enabled, last_fired_for_deadline
                ) VALUES (?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(1L, 3, 1, null),
            )
            close()
        }

        // 2. Auf v2 migrieren und Schema automatisch gegen exportiertes 2.json validieren
        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB_NAME,
            2,
            true,
            AboKillerDatabase.MIGRATION_1_2,
        )

        migratedDb.use { db ->
            // 3. Bestands-Abo inkl. neuer v2-Default-Spalten prüfen
            db.query(
                """
                SELECT id, uuid, name, price_cents, status, cancellation_deadline,
                       is_trial, customer_number, cancellation_email
                FROM subscriptions
                WHERE id = ?
                """.trimIndent(),
                arrayOf<Any>(1L),
            ).use { cursor ->
                assertTrue("Bestands-Abo muss nach Migration vorhanden sein.", cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals("11111111-1111-4111-8111-111111111111", cursor.getString(1))
                assertEquals("Netflix Standard", cursor.getString(2))
                assertEquals(1399L, cursor.getLong(3))
                assertEquals("ACTIVE", cursor.getString(4))
                assertEquals("2026-12-15", cursor.getString(5))
                assertEquals(0, cursor.getInt(6))
                assertTrue("customer_number muss standardmäßig NULL sein.", cursor.isNull(7))
                assertTrue("cancellation_email muss standardmäßig NULL sein.", cursor.isNull(8))
            }

            // 4. Zugehörige Erinnerungen müssen unverändert erhalten bleiben
            db.query(
                """
                SELECT days_before
                FROM reminder_offsets
                WHERE subscription_id = ?
                ORDER BY days_before DESC
                """.trimIndent(),
                arrayOf<Any>(1L),
            ).use { cursor ->
                assertEquals(2, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals(30, cursor.getInt(0))
                assertTrue(cursor.moveToNext())
                assertEquals(3, cursor.getInt(0))
            }

            // 5. Neues Probeabo mit Kundennummer und Kündigungs-E-Mail schreiben und lesen
            val trialValues = ContentValues().apply {
                put("uuid", "22222222-2222-4222-8222-222222222222")
                put("name", "Fitnessstudio Probe")
                put("provider", "FitGym GmbH")
                put("category", "FITNESS")
                put("price_cents", 2990L)
                put("currency_code", "EUR")
                put("billing_interval", "MONTHLY")
                put("status", "ACTIVE")
                put("cancellation_deadline", "2026-12-01")
                put("auto_renew", 1)
                put("created_at", createdAt)
                put("updated_at", updatedAt)
                put("is_trial", 1)
                put("customer_number", "KD-987654")
                put("cancellation_email", "kuendigung@fitgym.example")
            }
            val insertedId = db.insert(
                "subscriptions",
                SQLiteDatabase.CONFLICT_ABORT,
                trialValues,
            )
            assertTrue("Neues Probeabo muss erfolgreich eingefügt werden.", insertedId > 0L)

            db.query(
                """
                SELECT name, is_trial, customer_number, cancellation_email
                FROM subscriptions
                WHERE id = ?
                """.trimIndent(),
                arrayOf<Any>(insertedId),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Fitnessstudio Probe", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
                assertEquals("KD-987654", cursor.getString(2))
                assertEquals("kuendigung@fitgym.example", cursor.getString(3))
            }
        }
    }

    @Test
    fun migrate1To2_enforcesIsTrialIntegrityTriggerAfterMigration() {
        helper.createDatabase(TEST_DB_TRIGGER_NAME, 1).close()

        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB_TRIGGER_NAME,
            2,
            true,
            AboKillerDatabase.MIGRATION_1_2,
        )

        migratedDb.use { db ->
            val invalidValues = ContentValues().apply {
                put("uuid", "33333333-3333-4333-8333-333333333333")
                put("name", "Ungültiges Probeabo")
                put("category", "OTHER")
                put("price_cents", 999L)
                put("currency_code", "EUR")
                put("billing_interval", "MONTHLY")
                put("status", "ACTIVE")
                put("auto_renew", 1)
                put("created_at", 1_760_000_000_000L)
                put("updated_at", 1_760_000_000_000L)
                put("is_trial", 2)
            }

            assertThrows(SQLiteConstraintException::class.java) {
                db.insert("subscriptions", SQLiteDatabase.CONFLICT_ABORT, invalidValues)
            }
        }
    }

    companion object {
        private const val TEST_DB_NAME = "migration_1_to_2_test.db"
        private const val TEST_DB_TRIGGER_NAME = "migration_1_to_2_trigger_test.db"
    }
}
