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
 * Instrumentierter Room-Migrations-Test für Schema v2 -> v3 (`is_monthly_cancellable`)
 * sowie die vollständige Kettenmigration v1 -> v2 -> v3 über `ALL_MIGRATIONS`.
 */
@RunWith(AndroidJUnit4::class)
class Migration2To3Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AboKillerDatabase::class.java,
    )

    @Test
    fun migrate2To3_preservesExistingData_andSupportsMonthlyCancellable() {
        val createdAt = 1_760_000_000_000L
        val updatedAt = 1_760_000_100_000L

        // 1. v2-Datenbank erstellen und Bestands-Abo samt Erinnerungsstufe einfügen
        helper.createDatabase(TEST_DB_V2_TO_V3, 2).apply {
            execSQL(
                """
                INSERT INTO subscriptions (
                    id, uuid, name, provider, category, price_cents, currency_code,
                    billing_interval, status, cancellation_deadline, auto_renew,
                    created_at, updated_at, is_trial, customer_number, cancellation_email
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(
                    1L,
                    "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
                    "Spotify Duo",
                    "Spotify",
                    "STREAMING",
                    1499L,
                    "EUR",
                    "MONTHLY",
                    "ACTIVE",
                    "2026-12-20",
                    1,
                    createdAt,
                    updatedAt,
                    1,
                    "SP-100200",
                    "cancel@spotify.example",
                ),
            )
            execSQL(
                """
                INSERT INTO reminder_offsets (
                    subscription_id, days_before, is_enabled, last_fired_for_deadline
                ) VALUES (?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(1L, 14, 1, null),
            )
            close()
        }

        // 2. Auf v3 migrieren und gegen 3.json validieren
        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB_V2_TO_V3,
            3,
            true,
            AboKillerDatabase.MIGRATION_2_3,
        )

        migratedDb.use { db ->
            // 3. Bestands-Abo prüfen: alle v2-Werte intakt, is_monthly_cancellable == 0
            db.query(
                """
                SELECT id, uuid, name, price_cents, is_trial, customer_number,
                       cancellation_email, is_monthly_cancellable
                FROM subscriptions
                WHERE id = ?
                """.trimIndent(),
                arrayOf<Any>(1L),
            ).use { cursor ->
                assertTrue("Bestands-Abo muss nach Migration vorhanden sein.", cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", cursor.getString(1))
                assertEquals("Spotify Duo", cursor.getString(2))
                assertEquals(1499L, cursor.getLong(3))
                assertEquals(1, cursor.getInt(4))
                assertEquals("SP-100200", cursor.getString(5))
                assertEquals("cancel@spotify.example", cursor.getString(6))
                assertEquals(0, cursor.getInt(7))
            }

            // 4. Zugehörige Erinnerung bleibt erhalten
            db.query(
                "SELECT days_before FROM reminder_offsets WHERE subscription_id = ?",
                arrayOf<Any>(1L),
            ).use { cursor ->
                assertEquals(1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals(14, cursor.getInt(0))
            }

            // 5. Neues Abo mit is_monthly_cancellable = 1 schreiben und wieder lesen
            val monthlyValues = ContentValues().apply {
                put("uuid", "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb")
                put("name", "Mobilfunk Flex")
                put("provider", "Fraenk")
                put("category", "TELECOM")
                put("price_cents", 1000L)
                put("currency_code", "EUR")
                put("billing_interval", "MONTHLY")
                put("status", "ACTIVE")
                put("auto_renew", 1)
                put("created_at", createdAt)
                put("updated_at", updatedAt)
                put("is_trial", 0)
                put("is_monthly_cancellable", 1)
            }
            val insertedId = db.insert(
                "subscriptions",
                SQLiteDatabase.CONFLICT_ABORT,
                monthlyValues,
            )
            assertTrue("Neues monatlich kündbares Abo muss eingefügt werden.", insertedId > 0L)

            db.query(
                "SELECT name, is_monthly_cancellable FROM subscriptions WHERE id = ?",
                arrayOf<Any>(insertedId),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Mobilfunk Flex", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
            }
        }
    }

    @Test
    fun migrate2To3_enforcesIsMonthlyCancellableIntegrityTrigger() {
        helper.createDatabase(TEST_DB_V2_TO_V3_TRIGGER, 2).close()

        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB_V2_TO_V3_TRIGGER,
            3,
            true,
            AboKillerDatabase.MIGRATION_2_3,
        )

        migratedDb.use { db ->
            val invalidValues = ContentValues().apply {
                put("uuid", "cccccccc-cccc-4ccc-8ccc-cccccccccccc")
                put("name", "Ungültiger Boolean-Wert")
                put("category", "OTHER")
                put("price_cents", 500L)
                put("currency_code", "EUR")
                put("billing_interval", "MONTHLY")
                put("status", "ACTIVE")
                put("auto_renew", 1)
                put("created_at", 1_760_000_000_000L)
                put("updated_at", 1_760_000_000_000L)
                put("is_trial", 0)
                put("is_monthly_cancellable", 2)
            }

            assertThrows(SQLiteConstraintException::class.java) {
                db.insert("subscriptions", SQLiteDatabase.CONFLICT_ABORT, invalidValues)
            }
        }
    }

    @Test
    fun migrate1To3_fullChainViaAllMigrations_preservesDataAndTriggers() {
        val createdAt = 1_760_000_000_000L
        val updatedAt = 1_760_000_100_000L

        // 1. Ursprüngliche v1-Datenbank anlegen
        helper.createDatabase(TEST_DB_V1_TO_V3_CHAIN, 1).apply {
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
                    "dddddddd-dddd-4ddd-8ddd-dddddddddddd",
                    "Fitnessstudio Altvertrag",
                    "FitPlus",
                    "FITNESS",
                    3490L,
                    "EUR",
                    "MONTHLY",
                    "ACTIVE",
                    "2027-01-31",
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
            close()
        }

        // 2. Vollständige Kettenmigration 1 -> 2 -> 3 über ALL_MIGRATIONS ausführen
        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB_V1_TO_V3_CHAIN,
            3,
            true,
            *AboKillerDatabase.ALL_MIGRATIONS,
        )

        migratedDb.use { db ->
            // 3. v1-Bestands-Abo samt aller Defaults aus v2 & v3 prüfen
            db.query(
                """
                SELECT name, price_cents, is_trial, customer_number,
                       cancellation_email, is_monthly_cancellable
                FROM subscriptions
                WHERE id = ?
                """.trimIndent(),
                arrayOf<Any>(1L),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Fitnessstudio Altvertrag", cursor.getString(0))
                assertEquals(3490L, cursor.getLong(1))
                assertEquals(0, cursor.getInt(2))
                assertTrue(cursor.isNull(3))
                assertTrue(cursor.isNull(4))
                assertEquals(0, cursor.getInt(5))
            }

            // 4. Reminder bleibt über die gesamte Migrationskette erhalten
            db.query(
                "SELECT days_before FROM reminder_offsets WHERE subscription_id = ?",
                arrayOf<Any>(1L),
            ).use { cursor ->
                assertEquals(1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals(30, cursor.getInt(0))
            }

            // 5. v3-Integritätstrigger greift auch nach Kettenmigration
            val invalidMonthlyValues = ContentValues().apply {
                put("uuid", "eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee")
                put("name", "Trigger Test")
                put("category", "OTHER")
                put("price_cents", 100L)
                put("currency_code", "EUR")
                put("billing_interval", "MONTHLY")
                put("status", "ACTIVE")
                put("auto_renew", 1)
                put("created_at", createdAt)
                put("updated_at", updatedAt)
                put("is_trial", 0)
                put("is_monthly_cancellable", 2)
            }
            assertThrows(SQLiteConstraintException::class.java) {
                db.insert("subscriptions", SQLiteDatabase.CONFLICT_ABORT, invalidMonthlyValues)
            }
        }
    }

    companion object {
        private const val TEST_DB_V2_TO_V3 = "migration_2_to_3_test.db"
        private const val TEST_DB_V2_TO_V3_TRIGGER = "migration_2_to_3_trigger_test.db"
        private const val TEST_DB_V1_TO_V3_CHAIN = "migration_1_to_3_chain_test.db"
    }
}
