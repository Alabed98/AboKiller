package de.abokiller.domain.model

/**
 * Zeitspanne im Hintergrund, nach der die App-Sperre erneut greift.
 */
enum class AppLockTimeout(
    val dbValue: String,
    val timeoutMillis: Long,
) {
    IMMEDIATE(dbValue = "IMMEDIATE", timeoutMillis = 0L),
    ONE_MINUTE(dbValue = "ONE_MINUTE", timeoutMillis = 60_000L),
    FIVE_MINUTES(dbValue = "FIVE_MINUTES", timeoutMillis = 300_000L),
    ;

    companion object {
        fun fromDbValue(raw: String): AppLockTimeout =
            entries.firstOrNull { it.dbValue == raw } ?: IMMEDIATE
    }
}
