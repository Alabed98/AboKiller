package de.abokiller.security

import de.abokiller.domain.model.AppLockTimeout

/**
 * Reine Entscheidungslogik für das Sperren der App bei Kaltstart und Rückkehr
 * aus dem Hintergrund (Fail-Closed bei Clock-Anomalien, frei von Android-Abhängigkeiten).
 */
object AppLockPolicy {

    const val MAX_SUPPRESSION_WINDOW_MS: Long = 45_000L

    fun shouldLockOnForeground(
        appLockEnabled: Boolean,
        isDeviceAuthAvailable: Boolean,
        timeout: AppLockTimeout,
        backgroundedAtElapsedMs: Long?,
        nowElapsedMs: Long,
        suppressUntilElapsedMs: Long?,
    ): Boolean {
        if (!appLockEnabled || !isDeviceAuthAvailable) return false
        if (backgroundedAtElapsedMs == null) return true
        if (nowElapsedMs < backgroundedAtElapsedMs) return true
        if (suppressUntilElapsedMs != null && nowElapsedMs <= suppressUntilElapsedMs) {
            return false
        }
        if (timeout == AppLockTimeout.IMMEDIATE) return true
        return (nowElapsedMs - backgroundedAtElapsedMs) >= timeout.timeoutMillis
    }
}
