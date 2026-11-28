package de.abokiller.domain.model

/**
 * Abrechnungsintervall eines Abonnements.
 * [CUSTOM] wird nicht ungeprüft in Monats-/Jahressummen eingerechnet.
 */
enum class BillingInterval(val dbValue: String) {
    WEEKLY("WEEKLY"),
    MONTHLY("MONTHLY"),
    QUARTERLY("QUARTERLY"),
    SEMI_ANNUALLY("SEMI_ANNUALLY"),
    YEARLY("YEARLY"),
    CUSTOM("CUSTOM"),
    ;

    companion object {
        fun fromDbValue(value: String): BillingInterval =
            entries.firstOrNull { it.dbValue == value }
                ?: throw IllegalArgumentException("Unbekanntes BillingInterval: $value")
    }
}
