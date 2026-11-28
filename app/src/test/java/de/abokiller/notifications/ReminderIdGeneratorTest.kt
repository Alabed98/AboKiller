package de.abokiller.notifications

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class ReminderIdGeneratorTest {

    @Test
    fun `requestCode is deterministic for identical inputs`() {
        val first = ReminderIdGenerator.requestCode(subscriptionId = 42L, daysBefore = 14)
        val second = ReminderIdGenerator.requestCode(subscriptionId = 42L, daysBefore = 14)

        assertThat(first).isEqualTo(second)
    }

    @Test
    fun `requestCode is collision-free across subscriptions and reminder offsets`() {
        val codes = HashSet<Int>()
        val subscriptionIds = listOf(1L, 2L, 10L, 42L, 999L, 50_000L, ReminderIdGenerator.MAX_SUBSCRIPTION_ID)
        val offsets = listOf(0, 1, 3, 7, 14, 30, 90, 365, ReminderIdGenerator.MAX_DAYS_BEFORE)

        for (subId in subscriptionIds) {
            for (offset in offsets) {
                val code = ReminderIdGenerator.requestCode(subId, offset)
                assertThat(codes.add(code)).isTrue()
            }
        }
    }

    @Test
    fun `accepts exact boundary values`() {
        val minCode = ReminderIdGenerator.requestCode(
            subscriptionId = ReminderIdGenerator.MIN_SUBSCRIPTION_ID,
            daysBefore = ReminderIdGenerator.MIN_DAYS_BEFORE,
        )
        val maxCode = ReminderIdGenerator.requestCode(
            subscriptionId = ReminderIdGenerator.MAX_SUBSCRIPTION_ID,
            daysBefore = ReminderIdGenerator.MAX_DAYS_BEFORE,
        )

        assertThat(minCode).isEqualTo(1024)
        assertThat(maxCode).isEqualTo(Int.MAX_VALUE)
    }

    @Test
    fun `rejects out-of-range subscriptionId and daysBefore`() {
        assertThrows(IllegalArgumentException::class.java) {
            ReminderIdGenerator.requestCode(subscriptionId = 0L, daysBefore = 3)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ReminderIdGenerator.requestCode(
                subscriptionId = ReminderIdGenerator.MAX_SUBSCRIPTION_ID + 1L,
                daysBefore = 3,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            ReminderIdGenerator.requestCode(subscriptionId = 1L, daysBefore = -1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ReminderIdGenerator.requestCode(
                subscriptionId = 1L,
                daysBefore = ReminderIdGenerator.MAX_DAYS_BEFORE + 1,
            )
        }
    }
}
