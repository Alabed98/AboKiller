package de.abokiller.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import java.time.Instant
import java.time.LocalDate

/**
 * Room-Entity für ein Abonnement oder einen wiederkehrenden Vertrag.
 * Preise werden als ganze Cent-Beträge ([priceCents]) gespeichert;
 * reine Kalendertage als zeitzonenfreie ISO-8601-Strings ([LocalDate]).
 */
@Entity(
    tableName = "subscriptions",
    indices = [
        Index(
            value = ["uuid"],
            name = "index_subscriptions_uuid",
            unique = true,
        ),
        Index(
            value = ["status", "cancellation_deadline"],
            name = "index_subscriptions_status_deadline",
        ),
    ],
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "uuid")
    val uuid: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "provider")
    val provider: String? = null,
    @ColumnInfo(name = "category")
    val category: SubscriptionCategory,
    @ColumnInfo(name = "price_cents")
    val priceCents: Long,
    @ColumnInfo(name = "currency_code", defaultValue = "'EUR'")
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    @ColumnInfo(name = "billing_interval")
    val billingInterval: BillingInterval,
    @ColumnInfo(name = "custom_interval_label")
    val customIntervalLabel: String? = null,
    @ColumnInfo(name = "status", defaultValue = "'ACTIVE'")
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    @ColumnInfo(name = "start_date")
    val startDate: LocalDate? = null,
    @ColumnInfo(name = "next_payment_date")
    val nextPaymentDate: LocalDate? = null,
    @ColumnInfo(name = "cancellation_deadline")
    val cancellationDeadline: LocalDate? = null,
    @ColumnInfo(name = "contract_end_date")
    val contractEndDate: LocalDate? = null,
    @ColumnInfo(name = "notice_period_text")
    val noticePeriodText: String? = null,
    @ColumnInfo(name = "auto_renew", defaultValue = "1")
    val autoRenew: Boolean = true,
    @ColumnInfo(name = "reminder_hour")
    val reminderHour: Int? = null,
    @ColumnInfo(name = "reminder_minute")
    val reminderMinute: Int? = null,
    @ColumnInfo(name = "cancellation_url")
    val cancellationUrl: String? = null,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
    @ColumnInfo(name = "status_changed_at")
    val statusChangedAt: Instant? = null,
    @ColumnInfo(name = "is_trial", defaultValue = "0")
    val isTrial: Boolean = false,
    @ColumnInfo(name = "customer_number")
    val customerNumber: String? = null,
    @ColumnInfo(name = "cancellation_email")
    val cancellationEmail: String? = null,
    @ColumnInfo(name = "is_monthly_cancellable", defaultValue = "0")
    val isMonthlyCancellable: Boolean = false,
) {
    companion object {
        const val DEFAULT_CURRENCY_CODE: String = "EUR"
    }
}
