package de.abokiller.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * Konkreter berechneter Auslösezeitpunkt für eine lokale Kündigungserinnerung.
 */
data class ReminderTrigger(
    val subscriptionId: Long,
    val daysBefore: Int,
    val triggerAt: Instant,
    val cancellationDeadline: LocalDate,
)
