package de.abokiller.security

import com.google.common.truth.Truth.assertThat
import de.abokiller.domain.model.AppLockTimeout
import org.junit.Test

class AppLockPolicyTest {

    @Test
    fun `returns false when app lock is disabled`() {
        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = false,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.IMMEDIATE,
            backgroundedAtElapsedMs = null,
            nowElapsedMs = 10_000L,
            suppressUntilElapsedMs = null,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `returns false when device authentication is unavailable`() {
        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = false,
            timeout = AppLockTimeout.IMMEDIATE,
            backgroundedAtElapsedMs = null,
            nowElapsedMs = 10_000L,
            suppressUntilElapsedMs = null,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `returns false when suppression TTL is still active`() {
        val requestedAt = 10_000L
        val suppressUntil = requestedAt + AppLockPolicy.MAX_SUPPRESSION_WINDOW_MS

        val withinWindow = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.IMMEDIATE,
            backgroundedAtElapsedMs = requestedAt + 500L,
            nowElapsedMs = requestedAt + 10_000L,
            suppressUntilElapsedMs = suppressUntil,
        )
        val atExactBoundary = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.IMMEDIATE,
            backgroundedAtElapsedMs = requestedAt + 500L,
            nowElapsedMs = suppressUntil,
            suppressUntilElapsedMs = suppressUntil,
        )

        assertThat(withinWindow).isFalse()
        assertThat(atExactBoundary).isFalse()
    }

    @Test
    fun `locks when suppression TTL has expired`() {
        val requestedAt = 10_000L
        val suppressUntil = requestedAt + AppLockPolicy.MAX_SUPPRESSION_WINDOW_MS

        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.IMMEDIATE,
            backgroundedAtElapsedMs = requestedAt + 500L,
            nowElapsedMs = suppressUntil + 1L,
            suppressUntilElapsedMs = suppressUntil,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `returns true on cold start regardless of configured timeout or active suppression TTL`() {
        AppLockTimeout.entries.forEach { timeout ->
            val withoutSuppression = AppLockPolicy.shouldLockOnForeground(
                appLockEnabled = true,
                isDeviceAuthAvailable = true,
                timeout = timeout,
                backgroundedAtElapsedMs = null,
                nowElapsedMs = 5_000L,
                suppressUntilElapsedMs = null,
            )
            val withSuppressionTtl = AppLockPolicy.shouldLockOnForeground(
                appLockEnabled = true,
                isDeviceAuthAvailable = true,
                timeout = timeout,
                backgroundedAtElapsedMs = null,
                nowElapsedMs = 5_000L,
                suppressUntilElapsedMs = 5_000L + AppLockPolicy.MAX_SUPPRESSION_WINDOW_MS,
            )

            assertThat(withoutSuppression).isTrue()
            assertThat(withSuppressionTtl).isTrue()
        }
    }

    @Test
    fun `locks immediately for IMMEDIATE timeout even at zero elapsed time`() {
        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.IMMEDIATE,
            backgroundedAtElapsedMs = 10_000L,
            nowElapsedMs = 10_000L,
            suppressUntilElapsedMs = null,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `does not lock one millisecond before ONE_MINUTE timeout`() {
        val backgroundedAt = 100_000L
        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.ONE_MINUTE,
            backgroundedAtElapsedMs = backgroundedAt,
            nowElapsedMs = backgroundedAt + AppLockTimeout.ONE_MINUTE.timeoutMillis - 1L,
            suppressUntilElapsedMs = null,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `locks at exact ONE_MINUTE timeout boundary`() {
        val backgroundedAt = 100_000L
        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.ONE_MINUTE,
            backgroundedAtElapsedMs = backgroundedAt,
            nowElapsedMs = backgroundedAt + AppLockTimeout.ONE_MINUTE.timeoutMillis,
            suppressUntilElapsedMs = null,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `does not lock one millisecond before FIVE_MINUTES timeout`() {
        val backgroundedAt = 250_000L
        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.FIVE_MINUTES,
            backgroundedAtElapsedMs = backgroundedAt,
            nowElapsedMs = backgroundedAt + AppLockTimeout.FIVE_MINUTES.timeoutMillis - 1L,
            suppressUntilElapsedMs = null,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `locks at exact FIVE_MINUTES timeout boundary`() {
        val backgroundedAt = 250_000L
        val result = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.FIVE_MINUTES,
            backgroundedAtElapsedMs = backgroundedAt,
            nowElapsedMs = backgroundedAt + AppLockTimeout.FIVE_MINUTES.timeoutMillis,
            suppressUntilElapsedMs = null,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `fails closed when elapsed clock jumps backwards even with active suppression TTL`() {
        val withoutSuppression = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.FIVE_MINUTES,
            backgroundedAtElapsedMs = 50_000L,
            nowElapsedMs = 49_999L,
            suppressUntilElapsedMs = null,
        )
        val withSuppressionTtl = AppLockPolicy.shouldLockOnForeground(
            appLockEnabled = true,
            isDeviceAuthAvailable = true,
            timeout = AppLockTimeout.FIVE_MINUTES,
            backgroundedAtElapsedMs = 50_000L,
            nowElapsedMs = 49_999L,
            suppressUntilElapsedMs = 50_000L + AppLockPolicy.MAX_SUPPRESSION_WINDOW_MS,
        )

        assertThat(withoutSuppression).isTrue()
        assertThat(withSuppressionTtl).isTrue()
    }
}
