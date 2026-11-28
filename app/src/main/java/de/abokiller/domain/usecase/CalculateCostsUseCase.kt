package de.abokiller.domain.usecase

import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.CategoryCostBreakdown
import de.abokiller.domain.model.CostSummary
import de.abokiller.domain.model.NormalizedCost
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import javax.inject.Inject

/**
 * Berechnet normalisierte Monats- und Jahreskosten in ganzen Cent.
 *
 * Alle Standardintervalle (wöchentlich ×52/12, monatlich ×1, vierteljährlich ÷3,
 * halbjährlich ÷6, jährlich ÷12) lassen sich exakt als Zwölftel-Cent darstellen.
 * Zwischensummen werden rundungsfrei in [BigInteger] aggregiert; gerundet wird
 * erst im allerletzten Schritt ([RoundingMode.HALF_UP]) für die Anzeige.
 *
 * Aktive Probeabos (`isTrial == true`) zählen mit 0,00 € zu den laufenden Monats-,
 * Jahres- und Kategoriekosten; ihre potenziellen monatlichen Folgekosten werden
 * separat rundungsfrei in [CostSummary.trialPostMonthlyTotalCents] aggregiert.
 */
class CalculateCostsUseCase @Inject constructor() {

    operator fun invoke(subscriptions: List<Subscription>): CostSummary {
        if (subscriptions.isEmpty()) return CostSummary.EMPTY

        val subscriptionCosts = LinkedHashMap<Long, NormalizedCost>(subscriptions.size)
        val excludedCustomIds = LinkedHashSet<Long>()
        val categoryMonthlyTwelfths = LinkedHashMap<SubscriptionCategory, BigInteger>()
        val categoryYearlyCents = LinkedHashMap<SubscriptionCategory, BigInteger>()
        val categoryCounts = LinkedHashMap<SubscriptionCategory, Int>()

        var totalMonthlyTwelfths = BigInteger.ZERO
        var totalYearlyCents = BigInteger.ZERO
        var trialPostMonthlyTwelfths = BigInteger.ZERO
        var activeCount = 0
        var normalizedActiveCount = 0
        var activeTrialCount = 0

        for (subscription in subscriptions) {
            val exact = toExactCost(subscription.priceCents, subscription.billingInterval)
            subscriptionCosts[subscription.id] = if (exact != null) {
                NormalizedCost(
                    monthlyCents = roundTwelfthsToCents(exact.monthlyTwelfths),
                    yearlyCents = exact.yearlyCents.toExactLong(),
                    isNormalized = true,
                )
            } else {
                NormalizedCost(
                    monthlyCents = null,
                    yearlyCents = null,
                    isNormalized = false,
                )
            }

            if (!subscription.status.isActiveForCostsAndReminders) {
                continue
            }

            activeCount++

            if (subscription.isTrial) {
                activeTrialCount++
                if (exact != null) {
                    trialPostMonthlyTwelfths = trialPostMonthlyTwelfths.add(exact.monthlyTwelfths)
                }
                continue
            }

            if (exact == null) {
                excludedCustomIds.add(subscription.id)
                continue
            }

            normalizedActiveCount++
            totalMonthlyTwelfths = totalMonthlyTwelfths.add(exact.monthlyTwelfths)
            totalYearlyCents = totalYearlyCents.add(exact.yearlyCents)

            val category = subscription.category
            categoryMonthlyTwelfths[category] =
                (categoryMonthlyTwelfths[category] ?: BigInteger.ZERO).add(exact.monthlyTwelfths)
            categoryYearlyCents[category] =
                (categoryYearlyCents[category] ?: BigInteger.ZERO).add(exact.yearlyCents)
            categoryCounts[category] = (categoryCounts[category] ?: 0) + 1
        }

        val categoryBreakdowns = categoryMonthlyTwelfths.entries
            .map { (category, monthlyTwelfths) ->
                CategoryCostBreakdown(
                    category = category,
                    monthlyCents = roundTwelfthsToCents(monthlyTwelfths),
                    yearlyCents = (categoryYearlyCents[category] ?: BigInteger.ZERO).toExactLong(),
                    subscriptionCount = categoryCounts[category] ?: 0,
                )
            }
            .sortedWith(
                compareByDescending<CategoryCostBreakdown> { it.yearlyCents }
                    .thenBy { it.category.ordinal },
            )

        return CostSummary(
            monthlyTotalCents = roundTwelfthsToCents(totalMonthlyTwelfths),
            yearlyTotalCents = totalYearlyCents.toExactLong(),
            activeSubscriptionCount = activeCount,
            normalizedSubscriptionCount = normalizedActiveCount,
            excludedCustomIntervalCount = excludedCustomIds.size,
            excludedCustomSubscriptionIds = excludedCustomIds,
            categoryBreakdowns = categoryBreakdowns,
            subscriptionCosts = subscriptionCosts,
            activeTrialCount = activeTrialCount,
            trialPostMonthlyTotalCents = roundTwelfthsToCents(trialPostMonthlyTwelfths),
        )
    }

    fun calculateForSubscription(subscription: Subscription): NormalizedCost {
        val exact = toExactCost(subscription.priceCents, subscription.billingInterval)
            ?: return NormalizedCost(monthlyCents = null, yearlyCents = null, isNormalized = false)

        return NormalizedCost(
            monthlyCents = roundTwelfthsToCents(exact.monthlyTwelfths),
            yearlyCents = exact.yearlyCents.toExactLong(),
            isNormalized = true,
        )
    }

    private fun toExactCost(priceCents: Long, interval: BillingInterval): ExactCost? {
        require(priceCents >= 0L) { "Preis in Cent darf nicht negativ sein." }
        val cents = BigInteger.valueOf(priceCents)
        return when (interval) {
            BillingInterval.WEEKLY -> ExactCost(
                monthlyTwelfths = cents.multiply(FACTOR_52),
                yearlyCents = cents.multiply(FACTOR_52),
            )
            BillingInterval.MONTHLY -> ExactCost(
                monthlyTwelfths = cents.multiply(FACTOR_12),
                yearlyCents = cents.multiply(FACTOR_12),
            )
            BillingInterval.QUARTERLY -> ExactCost(
                monthlyTwelfths = cents.multiply(FACTOR_4),
                yearlyCents = cents.multiply(FACTOR_4),
            )
            BillingInterval.SEMI_ANNUALLY -> ExactCost(
                monthlyTwelfths = cents.multiply(FACTOR_2),
                yearlyCents = cents.multiply(FACTOR_2),
            )
            BillingInterval.YEARLY -> ExactCost(
                monthlyTwelfths = cents,
                yearlyCents = cents,
            )
            BillingInterval.CUSTOM -> null
        }
    }

    private fun BigInteger.toExactLong(): Long = BigDecimal(this).longValueExact()

    private fun roundTwelfthsToCents(twelfths: BigInteger): Long =
        BigDecimal(twelfths)
            .divide(TWELVE_DECIMAL, 0, RoundingMode.HALF_UP)
            .longValueExact()

    private data class ExactCost(
        val monthlyTwelfths: BigInteger,
        val yearlyCents: BigInteger,
    )

    private companion object {
        val FACTOR_2: BigInteger = BigInteger.valueOf(2L)
        val FACTOR_4: BigInteger = BigInteger.valueOf(4L)
        val FACTOR_12: BigInteger = BigInteger.valueOf(12L)
        val FACTOR_52: BigInteger = BigInteger.valueOf(52L)
        val TWELVE_DECIMAL: BigDecimal = BigDecimal.valueOf(12L)
    }
}
