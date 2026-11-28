package de.abokiller.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import de.abokiller.data.local.entity.ReminderOffsetEntity
import de.abokiller.data.local.entity.SchedulableReminderTuple
import java.time.LocalDate

/**
 * DAO für die normalisierte Erinnerungs-Tabelle `reminder_offsets`.
 * Unterstützt diff-basierte Aktualisierungen für stabile Alarm-IDs sowie eine
 * kompakte Join-Abfrage für Boot- und Zeitzonen-Rescheduling.
 */
@Dao
interface ReminderOffsetDao {

    /**
     * Lädt alle planbaren Erinnerungen: ausschließlich aktive Abos mit gesetztem
     * Kündigungstermin und aktivierter Erinnerungsstufe (`is_enabled = 1`).
     */
    @Query(
        """
        SELECT
            r.id AS reminder_id,
            s.id AS subscription_id,
            s.name AS subscription_name,
            s.cancellation_deadline AS cancellation_deadline,
            r.days_before AS days_before,
            s.reminder_hour AS reminder_hour,
            s.reminder_minute AS reminder_minute,
            r.last_fired_for_deadline AS last_fired_for_deadline
        FROM reminder_offsets r
        INNER JOIN subscriptions s ON s.id = r.subscription_id
        WHERE s.status = 'ACTIVE'
          AND s.cancellation_deadline IS NOT NULL
          AND r.is_enabled = 1
        ORDER BY s.cancellation_deadline ASC, r.days_before DESC
        """,
    )
    suspend fun getAllSchedulableReminders(): List<SchedulableReminderTuple>

    @Query(
        """
        SELECT * FROM reminder_offsets
        WHERE subscription_id = :subscriptionId
        ORDER BY days_before DESC
        """,
    )
    suspend fun getForSubscription(subscriptionId: Long): List<ReminderOffsetEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(reminders: List<ReminderOffsetEntity>): List<Long>

    @Update
    suspend fun update(reminder: ReminderOffsetEntity)

    @Query("DELETE FROM reminder_offsets WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT id FROM reminder_offsets")
    suspend fun getAllReminderIds(): List<Long>

    /**
     * Markiert eine Erinnerungsstufe als für die angegebene Kündigungsfrist zugestellt,
     * um doppelte Benachrichtigungen nach Reschedules zu verhindern.
     */
    @Query(
        """
        UPDATE reminder_offsets
        SET last_fired_for_deadline = :deadline
        WHERE subscription_id = :subscriptionId
          AND days_before = :daysBefore
        """,
    )
    suspend fun markFiredForDeadline(
        subscriptionId: Long,
        daysBefore: Int,
        deadline: LocalDate,
    )
}
