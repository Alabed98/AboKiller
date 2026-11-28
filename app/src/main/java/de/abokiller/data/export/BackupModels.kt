package de.abokiller.data.export

import de.abokiller.domain.model.Subscription
import java.time.Instant

/**
 * Validierter Inhalt einer AboCheck-JSON-Backup-Datei.
 */
data class BackupPayload(
    val schemaVersion: Int,
    val exportedAt: Instant,
    val subscriptions: List<Subscription>,
)

/**
 * Kategorisierte Fehlergründe beim Einlesen und Validieren eines Backups.
 */
enum class BackupError {
    INVALID_FORMAT,
    FILE_TOO_LARGE,
    UNSUPPORTED_VERSION,
    CORRUPTED_DATA,
    EMPTY_FILE,
}

/**
 * Fail-Closed-Ergebnis der Backup-Prüfung vor dem eigentlichen Import.
 */
sealed interface BackupParseResult {
    data class Success(val payload: BackupPayload) : BackupParseResult
    data class Failure(val error: BackupError) : BackupParseResult
}

/**
 * Import-Strategie bei bereits vorhandenen Abos auf dem Gerät.
 */
enum class BackupImportMode {
    MERGE,
    REPLACE,
}

/**
 * Zusammenfassung eines abgeschlossenen Backup-Imports.
 */
data class BackupImportResult(
    val addedCount: Int,
    val skippedCount: Int,
    val mode: BackupImportMode,
)
