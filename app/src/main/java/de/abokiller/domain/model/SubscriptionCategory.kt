package de.abokiller.domain.model

/**
 * Feste MVP-Kategorien zur Gruppierung von Abonnements und Verträgen.
 */
enum class SubscriptionCategory(val dbValue: String) {
    STREAMING("STREAMING"),
    FITNESS("FITNESS"),
    SOFTWARE("SOFTWARE"),
    TELECOM("TELECOM"),
    INSURANCE("INSURANCE"),
    NEWS_MEDIA("NEWS_MEDIA"),
    MOBILITY("MOBILITY"),
    UTILITIES("UTILITIES"),
    OTHER("OTHER"),
    ;

    companion object {
        fun fromDbValue(value: String): SubscriptionCategory =
            entries.firstOrNull { it.dbValue == value } ?: OTHER
    }
}
