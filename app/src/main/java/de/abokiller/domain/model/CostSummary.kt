package de.abokiller.domain.model

/**
 * Normalisierte Monats- und Jahreskosten eines einzelnen Abonnements in ganzen Cent.
 * Bei [isNormalized] == false (z. B. [BillingInterval.CUSTOM]) sind die Beträge null.
 */
data class NormalizedCost(
    val monthlyCents: Long?,
    val yearlyCents: Long?,
    val isNormalized: Boolean,
)

/**
 * Kostenaufschlüsselung pro Kategorie für aktive, reguläre und normalisierbare Abonnements.
 */
data class CategoryCostBreakdown(
    val category: SubscriptionCategory,
    val monthlyCents: Long,
    val yearlyCents: Long,
    val subscriptionCount: Int,
)

/**
 * Gesamtergebnis der Kostenberechnung über eine Menge von Abonnements.
 * Zwischensummen werden rundungsfrei aggregiert und erst für die Anzeige auf Cent gerundet.
 * Aktive Probeabos zählen aktuell mit 0,00 € und werden separat über [activeTrialCount]
 * sowie [trialPostMonthlyTotalCents] ausgewiesen.
 */
data class CostSummary(
    val monthlyTotalCents: Long,
    val yearlyTotalCents: Long,
    val activeSubscriptionCount: Int,
    val normalizedSubscriptionCount: Int,
    val excludedCustomIntervalCount: Int,
    val excludedCustomSubscriptionIds: Set<Long>,
    val categoryBreakdowns: List<CategoryCostBreakdown>,
    val subscriptionCosts: Map<Long, NormalizedCost>,
    val activeTrialCount: Int = 0,
    val trialPostMonthlyTotalCents: Long = 0L,
) {
    companion object {
        val EMPTY = CostSummary(
            monthlyTotalCents = 0L,
            yearlyTotalCents = 0L,
            activeSubscriptionCount = 0,
            normalizedSubscriptionCount = 0,
            excludedCustomIntervalCount = 0,
            excludedCustomSubscriptionIds = emptySet(),
            categoryBreakdowns = emptyList(),
            subscriptionCosts = emptyMap(),
            activeTrialCount = 0,
            trialPostMonthlyTotalCents = 0L,
        )
    }
}
