package de.abokiller.domain.model

import java.time.LocalDate

/**
 * Zustand der Kündigungsfrist eines Abonnements relativ zum aktuellen Kalendertag.
 */
sealed interface DeadlineState {
    /** Abo ist nicht aktiv (pausiert, gekündigt, beendet oder archiviert). */
    data object Inactive : DeadlineState

    /** Aktives Abo ohne eingetragenes spätestes Kündigungsdatum. */
    data object Missing : DeadlineState

    /** Aktives, reguläres Abo ohne feste Laufzeit („Monatlich kündbar“) ohne gesetztes Datum. */
    data object MonthlyCancellable : DeadlineState

    /** Kündigungstermin liegt in der Vergangenheit. */
    data class Overdue(
        val deadline: LocalDate,
        val daysOverdue: Long,
    ) : DeadlineState

    /** Spätester Kündigungstermin ist heute. */
    data class DueToday(
        val deadline: LocalDate,
    ) : DeadlineState

    /** Kündigungstermin in 1 bis 7 Tagen. */
    data class Urgent(
        val deadline: LocalDate,
        val daysRemaining: Long,
    ) : DeadlineState

    /** Kündigungstermin in 8 bis 30 Tagen. */
    data class Upcoming(
        val deadline: LocalDate,
        val daysRemaining: Long,
    ) : DeadlineState

    /** Kündigungstermin in mehr als 30 Tagen. */
    data class Safe(
        val deadline: LocalDate,
        val daysRemaining: Long,
    ) : DeadlineState
}
