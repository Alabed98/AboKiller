package de.abokiller.domain.model

/**
 * Lebenszyklus-Status eines Abonnements.
 * Nur Einträge im Status [ACTIVE] fließen in die Gesamtkosten ein und lösen Erinnerungen aus.
 */
enum class SubscriptionStatus(val dbValue: String) {
    ACTIVE("ACTIVE"),
    PAUSED("PAUSED"),
    CANCELLED("CANCELLED"),
    ENDED("ENDED"),
    ARCHIVED("ARCHIVED"),
    ;

    val isActiveForCostsAndReminders: Boolean
        get() = this == ACTIVE

    companion object {
        fun fromDbValue(value: String): SubscriptionStatus =
            entries.firstOrNull { it.dbValue == value }
                ?: throw IllegalArgumentException("Unbekannter SubscriptionStatus: $value")
    }
}
