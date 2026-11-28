package de.abokiller.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.abokiller.data.local.dao.ReminderOffsetDao
import de.abokiller.data.local.dao.SubscriptionDao
import de.abokiller.data.local.entity.ReminderOffsetEntity
import de.abokiller.data.local.entity.SubscriptionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Zentrale lokale Room-Datenbank für Abo-Killer (Offline-first, Version 3).
 * Schema-Export (`exportSchema = true`) ist zwingend aktiviert; in Produktiv-Builds
 * darf niemals `fallbackToDestructiveMigration()` verwendet werden.
 */
@Database(
    entities = [
        SubscriptionEntity::class,
        ReminderOffsetEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(AboKillerTypeConverters::class)
abstract class AboKillerDatabase : RoomDatabase() {

    abstract fun subscriptionDao(): SubscriptionDao

    abstract fun reminderOffsetDao(): ReminderOffsetDao

    /**
     * Führt nach einer vollständigen Datenlöschung oder einem vollständigen Backup-Import
     * (`BackupImportMode.REPLACE`) einen WAL-Checkpoint (TRUNCATE) und `VACUUM` aus,
     * damit gelöschte Finanzdaten physisch aus DB-Pages und WAL entfernt werden.
     * Muss außerhalb einer offenen Transaktion aufgerufen werden.
     */
    suspend fun checkpointAndVacuum() {
        withContext(Dispatchers.IO) {
            check(!inTransaction()) {
                "checkpointAndVacuum() darf nicht innerhalb einer aktiven Transaktion laufen."
            }
            val db = openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                cursor.moveToFirst()
            }
            db.execSQL("VACUUM")
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                cursor.moveToFirst()
            }
        }
    }

    companion object {
        const val DATABASE_NAME: String = "abo_killer.db"

        /**
         * Deterministische, verlustfreie Migration von Version 1 auf Version 2:
         * Ergänzt den Probeabo-Modus (`is_trial`) sowie optionale Kündigungsdaten
         * (`customer_number`, `cancellation_email`) und aktualisiert die v2-Integritätstrigger.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE subscriptions ADD COLUMN is_trial INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE subscriptions ADD COLUMN customer_number TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE subscriptions ADD COLUMN cancellation_email TEXT DEFAULT NULL")
                db.execSQL("DROP TRIGGER IF EXISTS trg_subscriptions_validate_insert")
                db.execSQL("DROP TRIGGER IF EXISTS trg_subscriptions_validate_update")
                installV2IntegrityTriggers(db)
            }
        }

        /**
         * Deterministische, verlustfreie Migration von Version 2 auf Version 3:
         * Ergänzt das Flag `is_monthly_cancellable` („Monatlich kündbar“) und aktualisiert
         * die `subscriptions`-Integritätstrigger auf den v3-Stand.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE subscriptions ADD COLUMN is_monthly_cancellable INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL("DROP TRIGGER IF EXISTS trg_subscriptions_validate_insert")
                db.execSQL("DROP TRIGGER IF EXISTS trg_subscriptions_validate_update")
                installIntegrityTriggers(db)
            }
        }

        /**
         * Zentrale Liste aller Schema-Migrationen (Single Source of Truth für Produktion und Tests).
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

        /**
         * Erstellt einen Room-Callback, der SQLite-Integritätstrigger als Defense-in-Depth
         * ergänzt (da Room keine nativen `@Check`-Annotationen generiert).
         */
        fun createIntegrityCallback(): Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                installIntegrityTriggers(db)
            }
        }

        /**
         * Installiert die aktuellen (v3) Integritätstrigger für Neuinstallationen (`onCreate`)
         * und nach Abschluss von [MIGRATION_2_3].
         */
        internal fun installIntegrityTriggers(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_subscriptions_validate_insert
                BEFORE INSERT ON subscriptions
                BEGIN
                    SELECT CASE
                        WHEN trim(NEW.name) = '' THEN RAISE(ABORT, 'name must not be blank')
                        WHEN NEW.price_cents < 0 THEN RAISE(ABORT, 'price_cents must be >= 0')
                        WHEN NEW.is_trial NOT IN (0, 1) THEN RAISE(ABORT, 'is_trial must be 0 or 1')
                        WHEN NEW.is_monthly_cancellable NOT IN (0, 1)
                            THEN RAISE(ABORT, 'is_monthly_cancellable must be 0 or 1')
                        WHEN (NEW.reminder_hour IS NULL) != (NEW.reminder_minute IS NULL)
                            THEN RAISE(ABORT, 'reminder_hour and reminder_minute must both be set or both null')
                        WHEN NEW.reminder_hour IS NOT NULL AND (NEW.reminder_hour < 0 OR NEW.reminder_hour > 23)
                            THEN RAISE(ABORT, 'reminder_hour must be between 0 and 23')
                        WHEN NEW.reminder_minute IS NOT NULL AND (NEW.reminder_minute < 0 OR NEW.reminder_minute > 59)
                            THEN RAISE(ABORT, 'reminder_minute must be between 0 and 59')
                    END;
                END;
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_subscriptions_validate_update
                BEFORE UPDATE ON subscriptions
                BEGIN
                    SELECT CASE
                        WHEN trim(NEW.name) = '' THEN RAISE(ABORT, 'name must not be blank')
                        WHEN NEW.price_cents < 0 THEN RAISE(ABORT, 'price_cents must be >= 0')
                        WHEN NEW.is_trial NOT IN (0, 1) THEN RAISE(ABORT, 'is_trial must be 0 or 1')
                        WHEN NEW.is_monthly_cancellable NOT IN (0, 1)
                            THEN RAISE(ABORT, 'is_monthly_cancellable must be 0 or 1')
                        WHEN (NEW.reminder_hour IS NULL) != (NEW.reminder_minute IS NULL)
                            THEN RAISE(ABORT, 'reminder_hour and reminder_minute must both be set or both null')
                        WHEN NEW.reminder_hour IS NOT NULL AND (NEW.reminder_hour < 0 OR NEW.reminder_hour > 23)
                            THEN RAISE(ABORT, 'reminder_hour must be between 0 and 23')
                        WHEN NEW.reminder_minute IS NOT NULL AND (NEW.reminder_minute < 0 OR NEW.reminder_minute > 59)
                            THEN RAISE(ABORT, 'reminder_minute must be between 0 and 59')
                    END;
                END;
                """.trimIndent(),
            )
            installReminderOffsetTriggers(db)
        }

        /**
         * Historischer v2-Trigger-Stand (ohne `is_monthly_cancellable`), damit [MIGRATION_1_2]
         * sowohl einzeln als auch in der Kettenmigration `1 -> 2 -> 3` fehlerfrei läuft.
         */
        private fun installV2IntegrityTriggers(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_subscriptions_validate_insert
                BEFORE INSERT ON subscriptions
                BEGIN
                    SELECT CASE
                        WHEN trim(NEW.name) = '' THEN RAISE(ABORT, 'name must not be blank')
                        WHEN NEW.price_cents < 0 THEN RAISE(ABORT, 'price_cents must be >= 0')
                        WHEN NEW.is_trial NOT IN (0, 1) THEN RAISE(ABORT, 'is_trial must be 0 or 1')
                        WHEN (NEW.reminder_hour IS NULL) != (NEW.reminder_minute IS NULL)
                            THEN RAISE(ABORT, 'reminder_hour and reminder_minute must both be set or both null')
                        WHEN NEW.reminder_hour IS NOT NULL AND (NEW.reminder_hour < 0 OR NEW.reminder_hour > 23)
                            THEN RAISE(ABORT, 'reminder_hour must be between 0 and 23')
                        WHEN NEW.reminder_minute IS NOT NULL AND (NEW.reminder_minute < 0 OR NEW.reminder_minute > 59)
                            THEN RAISE(ABORT, 'reminder_minute must be between 0 and 59')
                    END;
                END;
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_subscriptions_validate_update
                BEFORE UPDATE ON subscriptions
                BEGIN
                    SELECT CASE
                        WHEN trim(NEW.name) = '' THEN RAISE(ABORT, 'name must not be blank')
                        WHEN NEW.price_cents < 0 THEN RAISE(ABORT, 'price_cents must be >= 0')
                        WHEN NEW.is_trial NOT IN (0, 1) THEN RAISE(ABORT, 'is_trial must be 0 or 1')
                        WHEN (NEW.reminder_hour IS NULL) != (NEW.reminder_minute IS NULL)
                            THEN RAISE(ABORT, 'reminder_hour and reminder_minute must both be set or both null')
                        WHEN NEW.reminder_hour IS NOT NULL AND (NEW.reminder_hour < 0 OR NEW.reminder_hour > 23)
                            THEN RAISE(ABORT, 'reminder_hour must be between 0 and 23')
                        WHEN NEW.reminder_minute IS NOT NULL AND (NEW.reminder_minute < 0 OR NEW.reminder_minute > 59)
                            THEN RAISE(ABORT, 'reminder_minute must be between 0 and 59')
                    END;
                END;
                """.trimIndent(),
            )
            installReminderOffsetTriggers(db)
        }

        private fun installReminderOffsetTriggers(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_reminder_offsets_validate_insert
                BEFORE INSERT ON reminder_offsets
                BEGIN
                    SELECT CASE
                        WHEN NEW.days_before < 0 THEN RAISE(ABORT, 'days_before must be >= 0')
                    END;
                END;
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_reminder_offsets_validate_update
                BEFORE UPDATE ON reminder_offsets
                BEGIN
                    SELECT CASE
                        WHEN NEW.days_before < 0 THEN RAISE(ABORT, 'days_before must be >= 0')
                    END;
                END;
                """.trimIndent(),
            )
        }
    }
}
