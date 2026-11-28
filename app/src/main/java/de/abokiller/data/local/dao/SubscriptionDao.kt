package de.abokiller.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import de.abokiller.data.local.entity.StatusCountTuple
import de.abokiller.data.local.entity.SubscriptionEntity
import de.abokiller.data.local.entity.SubscriptionWithReminders
import de.abokiller.domain.model.SubscriptionStatus
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * DAO für alle Lese- und Schreibzugriffe auf die Tabelle `subscriptions`.
 * Alle Abfragen sind parametrisiert und laufen über Room-Flows oder `suspend`-Funktionen
 * abseits des Android Main Threads.
 */
@Dao
interface SubscriptionDao {

    /**
     * Beobachtet alle aktiven Abos für das Dashboard.
     * Einträge mit konkretem Kündigungstermin stehen chronologisch oben („Als Nächstes kündigen“),
     * Einträge ohne Kündigungstermin folgen alphabetisch am Ende.
     */
    @Query(
        """
        SELECT * FROM subscriptions
        WHERE status = 'ACTIVE'
        ORDER BY
            CASE WHEN cancellation_deadline IS NULL THEN 1 ELSE 0 END ASC,
            cancellation_deadline ASC,
            name COLLATE NOCASE ASC
        """,
    )
    fun observeActiveSubscriptions(): Flow<List<SubscriptionEntity>>

    /**
     * Beobachtet alle aktiven Abos inklusive ihrer Erinnerungsstufen in einer konsistenten Transaktion.
     */
    @Transaction
    @Query(
        """
        SELECT * FROM subscriptions
        WHERE status = 'ACTIVE'
        ORDER BY
            CASE WHEN cancellation_deadline IS NULL THEN 1 ELSE 0 END ASC,
            cancellation_deadline ASC,
            name COLLATE NOCASE ASC
        """,
    )
    fun observeActiveSubscriptionsWithReminders(): Flow<List<SubscriptionWithReminders>>

    /**
     * Beobachtet Abos für frei wählbare Status-Filter (z. B. pausiert, gekündigt, beendet, archiviert).
     */
    @Query(
        """
        SELECT * FROM subscriptions
        WHERE status IN (:statuses)
        ORDER BY
            COALESCE(status_changed_at, updated_at) DESC,
            name COLLATE NOCASE ASC
        """,
    )
    fun observeByStatuses(statuses: List<SubscriptionStatus>): Flow<List<SubscriptionEntity>>

    /**
     * Beobachtet die Anzahl der Abos gruppiert nach Status (für Zähler in Filter-Chips).
     */
    @Query(
        """
        SELECT status AS status, COUNT(*) AS count
        FROM subscriptions
        GROUP BY status
        """,
    )
    fun observeCountByStatus(): Flow<List<StatusCountTuple>>

    /**
     * Beobachtet ein einzelnes Abo samt Erinnerungsstufen für die Detailansicht.
     */
    @Transaction
    @Query("SELECT * FROM subscriptions WHERE id = :subscriptionId")
    fun observeSubscriptionWithReminders(subscriptionId: Long): Flow<SubscriptionWithReminders?>

    /**
     * Einmaliges Laden eines Abos samt Erinnerungsstufen (z. B. für das Bearbeiten-Formular).
     */
    @Transaction
    @Query("SELECT * FROM subscriptions WHERE id = :subscriptionId")
    suspend fun getSubscriptionWithReminders(subscriptionId: Long): SubscriptionWithReminders?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SubscriptionEntity): Long

    @Update
    suspend fun update(entity: SubscriptionEntity): Int

    @Query(
        """
        UPDATE subscriptions
        SET status = :status,
            status_changed_at = :statusChangedAt,
            updated_at = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateStatus(
        id: Long,
        status: SubscriptionStatus,
        statusChangedAt: Instant,
        updatedAt: Instant,
    ): Int

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    /**
     * Löscht alle Abos; zugehörige `reminder_offsets` werden über `ON DELETE CASCADE` mitgelöscht.
     */
    @Query("DELETE FROM subscriptions")
    suspend fun deleteAllSubscriptions()

    /**
     * Lädt alle Abos samt Erinnerungsstufen (vorbereitet für Post-MVP Datenexport).
     */
    @Transaction
    @Query("SELECT * FROM subscriptions ORDER BY created_at ASC")
    suspend fun getAllSubscriptionsWithReminders(): List<SubscriptionWithReminders>

    /**
     * Lädt alle vorhandenen UUIDs für die effiziente Deduplizierung beim Backup-Import (Merge).
     */
    @Query("SELECT uuid FROM subscriptions")
    suspend fun getAllUuids(): List<String>
}
