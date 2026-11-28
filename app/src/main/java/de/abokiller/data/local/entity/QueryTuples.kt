package de.abokiller.data.local.entity

import androidx.room.ColumnInfo
import de.abokiller.domain.model.SubscriptionStatus
import java.time.LocalDate

/**
 * Schlanke Join-Projektion für den Alarm-/Benachrichtigungsplaner (z. B. nach Geräteneustart
 * oder Zeitzonenwechsel), ohne unnötige Freitextfelder zu laden.
 */
data class SchedulableReminderTuple(
    @ColumnInfo(name = "reminder_id")
    val reminderId: Long,
    @ColumnInfo(name = "subscription_id")
    val subscriptionId: Long,
    @ColumnInfo(name = "subscription_name")
    val subscriptionName: String,
    @ColumnInfo(name = "cancellation_deadline")
    val cancellationDeadline: LocalDate,
    @ColumnInfo(name = "days_before")
    val daysBefore: Int,
    @ColumnInfo(name = "reminder_hour")
    val reminderHour: Int?,
    @ColumnInfo(name = "reminder_minute")
    val reminderMinute: Int?,
    @ColumnInfo(name = "last_fired_for_deadline")
    val lastFiredForDeadline: LocalDate?,
)

/**
 * Aggregations-Projektion für die Anzahl der Abos je Status (z. B. für Filter-Chip-Zähler).
 */
data class StatusCountTuple(
    @ColumnInfo(name = "status")
    val status: SubscriptionStatus,
    @ColumnInfo(name = "count")
    val count: Int,
)
