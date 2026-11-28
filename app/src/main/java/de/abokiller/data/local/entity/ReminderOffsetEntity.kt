package de.abokiller.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Normalisierte 1:n-Erinnerungsstufe pro Abo.
 * Die generierte [id] dient als stabile Basis für Android-Alarm-/Benachrichtigungs-IDs.
 * [lastFiredForDeadline] verhindert doppelte Zustellungen für dieselbe Kündigungsfrist.
 */
@Entity(
    tableName = "reminder_offsets",
    foreignKeys = [
        ForeignKey(
            entity = SubscriptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscription_id"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(
            value = ["subscription_id", "days_before"],
            name = "index_reminder_offsets_sub_days",
            unique = true,
        ),
    ],
)
data class ReminderOffsetEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "subscription_id")
    val subscriptionId: Long,
    @ColumnInfo(name = "days_before")
    val daysBefore: Int,
    @ColumnInfo(name = "is_enabled", defaultValue = "1")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "last_fired_for_deadline")
    val lastFiredForDeadline: LocalDate? = null,
)
