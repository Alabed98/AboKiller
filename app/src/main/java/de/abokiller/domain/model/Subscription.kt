package de.abokiller.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * Zentrales Domänenmodell eines Abonnements oder wiederkehrenden Vertrags.
 * Preise werden ausschließlich als ganze Cent-Beträge ([priceCents]) gehalten.
 * Bei einem aktiven Probeabo ([isTrial] == true) repräsentiert [priceCents] den
 * Folgepreis nach Ablauf der Testphase; während der Testphase zählt es mit 0,00 €.
 */
data class Subscription(
    val id: Long = 0L,
    val uuid: String = "",
    val name: String,
    val provider: String? = null,
    val category: SubscriptionCategory,
    val priceCents: Long,
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val billingInterval: BillingInterval,
    val customIntervalLabel: String? = null,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val startDate: LocalDate? = null,
    val nextPaymentDate: LocalDate? = null,
    val cancellationDeadline: LocalDate? = null,
    val contractEndDate: LocalDate? = null,
    val noticePeriodText: String? = null,
    val autoRenew: Boolean = true,
    val reminderDaysBefore: List<Int> = DEFAULT_REMINDER_DAYS,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val cancellationUrl: String? = null,
    val notes: String? = null,
    val createdAt: Instant = Instant.EPOCH,
    val updatedAt: Instant = Instant.EPOCH,
    val statusChangedAt: Instant? = null,
    val isTrial: Boolean = false,
    val customerNumber: String? = null,
    val cancellationEmail: String? = null,
    val isMonthlyCancellable: Boolean = false,
) {
    companion object {
        val DEFAULT_REMINDER_DAYS: List<Int> = listOf(30, 14, 3)
        val DEFAULT_TRIAL_REMINDER_DAYS: List<Int> = listOf(3, 1, 0)
        const val DEFAULT_CURRENCY_CODE: String = "EUR"
    }
}
