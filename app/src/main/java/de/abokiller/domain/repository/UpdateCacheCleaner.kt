package de.abokiller.domain.repository

/**
 * Domänen-Port zum Bereinigen zwischengespeicherter APK-Update-Dateien
 * (z. B. beim vollständigen Zurücksetzen aller App-Daten).
 */
interface UpdateCacheCleaner {
    suspend fun clearUpdateCache()
}
