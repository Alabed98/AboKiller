package de.abokiller.data.local

import androidx.room.TypeConverter
import de.abokiller.domain.model.BillingInterval
import de.abokiller.domain.model.SubscriptionCategory
import de.abokiller.domain.model.SubscriptionStatus
import java.time.Instant
import java.time.LocalDate

/**
 * Zentrale Room-TypeConverter für Zeit- und Enum-Typen.
 * - [LocalDate] wird als ISO-8601-String (`YYYY-MM-DD`) gespeichert (zeitzonenfrei und
 *   lexikografisch chronologisch sortierbar).
 * - [Instant] wird als UTC-EpochMillis ([Long]) gespeichert.
 * - Enums werden über ihre stabilen [dbValue]-String-Codes persistiert (nie über `ordinal`).
 */
class AboKillerTypeConverters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun fromSubscriptionStatus(value: SubscriptionStatus?): String? = value?.dbValue

    @TypeConverter
    fun toSubscriptionStatus(value: String?): SubscriptionStatus? =
        value?.let(SubscriptionStatus::fromDbValue)

    @TypeConverter
    fun fromBillingInterval(value: BillingInterval?): String? = value?.dbValue

    @TypeConverter
    fun toBillingInterval(value: String?): BillingInterval? =
        value?.let(BillingInterval::fromDbValue)

    @TypeConverter
    fun fromSubscriptionCategory(value: SubscriptionCategory?): String? = value?.dbValue

    @TypeConverter
    fun toSubscriptionCategory(value: String?): SubscriptionCategory? =
        value?.let(SubscriptionCategory::fromDbValue)
}
