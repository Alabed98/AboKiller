package de.abokiller.domain

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.CostSummary
import de.abokiller.domain.model.Subscription
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import de.abokiller.domain.usecase.CalculateCostsUseCase
import org.junit.Assert.assertThrows
import org.junit.Test

class CalculateCostsUseCaseTest {

    private val useCase = CalculateCostsUseCase()

    @Test
    fun `empty list returns empty summary`() {
        assertThat(useCase(emptyList())).isEqualTo(CostSummary.EMPTY)
    }

    @Test
    fun `normalizes all five standard billing intervals accurately`() {
        val weekly = subscription(id = 1L, priceCents = 1000L, interval = BillingInterval.WEEKLY)
        val monthly = subscription(id = 2L, priceCents = 999L, interval = BillingInterval.MONTHLY)
        val quarterly = subscription(id = 3L, priceCents = 3000L, interval = BillingInterval.QUARTERLY)
        val semiAnnually = subscription(id = 4L, priceCents = 6000L, interval = BillingInterval.SEMI_ANNUALLY)
        val yearly = subscription(id = 5L, priceCents = 12000L, interval = BillingInterval.YEARLY)

        // wöchentlich 10,00 € -> 1000 * 52 / 12 = 4333,33... -> 4333 Cent/Monat, 52000 Cent/Jahr
        val weeklyCost = useCase.calculateForSubscription(weekly)
        assertThat(weeklyCost.monthlyCents).isEqualTo(4333L)
        assertThat(weeklyCost.yearlyCents).isEqualTo(52000L)
        assertThat(weeklyCost.isNormalized).isTrue()

        // monatlich 9,99 € -> 999 Cent/Monat, 11988 Cent/Jahr
        val monthlyCost = useCase.calculateForSubscription(monthly)
        assertThat(monthlyCost.monthlyCents).isEqualTo(999L)
        assertThat(monthlyCost.yearlyCents).isEqualTo(11988L)

        // vierteljährlich 30,00 € -> 1000 Cent/Monat, 12000 Cent/Jahr
        val quarterlyCost = useCase.calculateForSubscription(quarterly)
        assertThat(quarterlyCost.monthlyCents).isEqualTo(1000L)
        assertThat(quarterlyCost.yearlyCents).isEqualTo(12000L)

        // halbjährlich 60,00 € -> 1000 Cent/Monat, 12000 Cent/Jahr
        val semiCost = useCase.calculateForSubscription(semiAnnually)
        assertThat(semiCost.monthlyCents).isEqualTo(1000L)
        assertThat(semiCost.yearlyCents).isEqualTo(12000L)

        // jährlich 120,00 € -> 1000 Cent/Monat, 12000 Cent/Jahr
        val yearlyCost = useCase.calculateForSubscription(yearly)
        assertThat(yearlyCost.monthlyCents).isEqualTo(1000L)
        assertThat(yearlyCost.yearlyCents).isEqualTo(12000L)
    }

    @Test
    fun `aggregates without intermediate rounding errors`() {
        // Drei Quartalsabos à 10,00 € (je 3,3333... €/Monat):
        // Mit Zwischenrundung wäre es 3 * 333 = 999 Cent, exakt ist es 1000 Cent!
        val subs = listOf(
            subscription(id = 1L, priceCents = 1000L, interval = BillingInterval.QUARTERLY),
            subscription(id = 2L, priceCents = 1000L, interval = BillingInterval.QUARTERLY),
            subscription(id = 3L, priceCents = 1000L, interval = BillingInterval.QUARTERLY),
        )

        val summary = useCase(subs)

        assertThat(summary.monthlyTotalCents).isEqualTo(1000L)
        assertThat(summary.yearlyTotalCents).isEqualTo(12000L)
    }

    @Test
    fun `aggregates twelve one-cent yearly subscriptions to one cent per month`() {
        val subs = (1L..12L).map { id ->
            subscription(id = id, priceCents = 1L, interval = BillingInterval.YEARLY)
        }

        val summary = useCase(subs)

        assertThat(summary.monthlyTotalCents).isEqualTo(1L)
        assertThat(summary.yearlyTotalCents).isEqualTo(12L)
    }

    @Test
    fun `rounds final monthly display value using half up`() {
        val halfCent = subscription(id = 1L, priceCents = 6L, interval = BillingInterval.YEARLY)
        val belowHalf = subscription(id = 2L, priceCents = 5L, interval = BillingInterval.YEARLY)

        assertThat(useCase(listOf(halfCent)).monthlyTotalCents).isEqualTo(1L)
        assertThat(useCase(listOf(belowHalf)).monthlyTotalCents).isEqualTo(0L)
    }

    @Test
    fun `excludes custom interval from totals and tracks count and ids`() {
        val subs = listOf(
            subscription(id = 1L, priceCents = 1000L, interval = BillingInterval.MONTHLY),
            subscription(id = 2L, priceCents = 5000L, interval = BillingInterval.CUSTOM),
            subscription(id = 3L, priceCents = 2500L, interval = BillingInterval.CUSTOM),
        )

        val summary = useCase(subs)

        assertThat(summary.monthlyTotalCents).isEqualTo(1000L)
        assertThat(summary.yearlyTotalCents).isEqualTo(12000L)
        assertThat(summary.activeSubscriptionCount).isEqualTo(3)
        assertThat(summary.normalizedSubscriptionCount).isEqualTo(1)
        assertThat(summary.excludedCustomIntervalCount).isEqualTo(2)
        assertThat(summary.excludedCustomSubscriptionIds).containsExactly(2L, 3L)
        assertThat(summary.subscriptionCosts[2L]?.isNormalized).isFalse()
        assertThat(summary.subscriptionCosts[2L]?.monthlyCents).isNull()
    }

    @Test
    fun `excludes non-active statuses from totals and category breakdowns`() {
        val subs = listOf(
            subscription(id = 1L, priceCents = 1200L, status = SubscriptionStatus.ACTIVE),
            subscription(id = 2L, priceCents = 2000L, status = SubscriptionStatus.PAUSED),
            subscription(id = 3L, priceCents = 3000L, status = SubscriptionStatus.CANCELLED),
            subscription(id = 4L, priceCents = 4000L, status = SubscriptionStatus.ENDED),
            subscription(id = 5L, priceCents = 5000L, status = SubscriptionStatus.ARCHIVED),
        )

        val summary = useCase(subs)

        assertThat(summary.monthlyTotalCents).isEqualTo(1200L)
        assertThat(summary.yearlyTotalCents).isEqualTo(14400L)
        assertThat(summary.activeSubscriptionCount).isEqualTo(1)
        assertThat(summary.categoryBreakdowns).hasSize(1)
        // Einzelkosten bleiben auch für archivierte Einträge abrufbar
        assertThat(summary.subscriptionCosts[5L]?.monthlyCents).isEqualTo(5000L)
    }

    @Test
    fun `groups category breakdowns sorted descending by yearly cost`() {
        val subs = listOf(
            subscription(
                id = 1L,
                priceCents = 1000L,
                category = SubscriptionCategory.STREAMING,
                interval = BillingInterval.MONTHLY,
            ),
            subscription(
                id = 2L,
                priceCents = 500L,
                category = SubscriptionCategory.STREAMING,
                interval = BillingInterval.MONTHLY,
            ),
            subscription(
                id = 3L,
                priceCents = 4000L,
                category = SubscriptionCategory.FITNESS,
                interval = BillingInterval.MONTHLY,
            ),
            subscription(
                id = 4L,
                priceCents = 6000L,
                category = SubscriptionCategory.SOFTWARE,
                interval = BillingInterval.YEARLY,
            ),
        )

        val summary = useCase(subs)

        assertThat(summary.categoryBreakdowns.map { it.category }).containsExactly(
            SubscriptionCategory.FITNESS,
            SubscriptionCategory.STREAMING,
            SubscriptionCategory.SOFTWARE,
        ).inOrder()
        assertThat(summary.categoryBreakdowns[1].monthlyCents).isEqualTo(1500L)
        assertThat(summary.categoryBreakdowns[1].subscriptionCount).isEqualTo(2)
    }

    @Test
    fun `active trial subscription counts zero in running costs and tracks post-trial monthly total`() {
        val subs = listOf(
            subscription(id = 1L, priceCents = 1000L, interval = BillingInterval.MONTHLY),
            subscription(
                id = 2L,
                priceCents = 12000L,
                interval = BillingInterval.YEARLY,
                category = SubscriptionCategory.SOFTWARE,
                isTrial = true,
            ),
        )

        val summary = useCase(subs)

        assertThat(summary.monthlyTotalCents).isEqualTo(1000L)
        assertThat(summary.yearlyTotalCents).isEqualTo(12000L)
        assertThat(summary.activeSubscriptionCount).isEqualTo(2)
        assertThat(summary.activeTrialCount).isEqualTo(1)
        assertThat(summary.trialPostMonthlyTotalCents).isEqualTo(1000L)
        assertThat(summary.categoryBreakdowns.map { it.category })
            .containsExactly(SubscriptionCategory.STREAMING)
        // Folgepreis bleibt pro Abo abrufbar
        assertThat(summary.subscriptionCosts[2L]?.monthlyCents).isEqualTo(1000L)
        assertThat(summary.subscriptionCosts[2L]?.yearlyCents).isEqualTo(12000L)
    }

    @Test
    fun `multiple active trials aggregate post-trial monthly costs without intermediate rounding and ignore inactive trials`() {
        val subs = listOf(
            subscription(id = 1L, priceCents = 1000L, interval = BillingInterval.QUARTERLY, isTrial = true),
            subscription(id = 2L, priceCents = 1000L, interval = BillingInterval.QUARTERLY, isTrial = true),
            subscription(id = 3L, priceCents = 1000L, interval = BillingInterval.QUARTERLY, isTrial = true),
            subscription(
                id = 4L,
                priceCents = 9999L,
                interval = BillingInterval.MONTHLY,
                status = SubscriptionStatus.CANCELLED,
                isTrial = true,
            ),
            subscription(
                id = 5L,
                priceCents = 4999L,
                interval = BillingInterval.MONTHLY,
                status = SubscriptionStatus.PAUSED,
                isTrial = true,
            ),
        )

        val summary = useCase(subs)

        assertThat(summary.monthlyTotalCents).isEqualTo(0L)
        assertThat(summary.yearlyTotalCents).isEqualTo(0L)
        assertThat(summary.activeTrialCount).isEqualTo(3)
        assertThat(summary.trialPostMonthlyTotalCents).isEqualTo(1000L)
        assertThat(summary.categoryBreakdowns).isEmpty()
    }

    @Test
    fun `negative price throws IllegalArgumentException`() {
        val invalid = subscription(id = 1L, priceCents = -100L)
        assertThrows(IllegalArgumentException::class.java) {
            useCase(listOf(invalid))
        }
    }

    private fun subscription(
        id: Long,
        priceCents: Long,
        interval: BillingInterval = BillingInterval.MONTHLY,
        category: SubscriptionCategory = SubscriptionCategory.STREAMING,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        isTrial: Boolean = false,
    ) = Subscription(
        id = id,
        name = "Abo $id",
        category = category,
        priceCents = priceCents,
        billingInterval = interval,
        status = status,
        isTrial = isTrial,
    )
}
