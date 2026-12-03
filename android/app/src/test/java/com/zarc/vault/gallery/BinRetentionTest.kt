package com.zarc.vault.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the recycle bin retention rule.
 *
 * The rule is deliberately extractable: the bins of the normal area and of the
 * private area must expire on exactly the same schedule, and the "days left"
 * labels must never claim days that the vault still holds. Keeping it free of
 * Android and JNI means the promise itself is tested, not just its wiring.
 */
class BinRetentionTest {

    private val day = 24L * 60 * 60 * 1000L
    private val now = 1_700_000_000_000L

    @Test
    fun anItemInsideItsWindowIsKept() {
        assertFalse("29 days must be kept", BinRetention.isExpired(now - 29 * day, now))
        assertFalse("one millisecond short of 30 days must be kept", BinRetention.isExpired(now - BinRetention.RETENTION_MILLIS + 1, now))
    }

    @Test
    fun anItemAtThirtyDaysIsShredded() {
        assertTrue("exactly 30 days must expire", BinRetention.isExpired(now - BinRetention.RETENTION_MILLIS, now))
        assertTrue("31 days must expire", BinRetention.isExpired(now - 31 * day, now))
        assertTrue("34 days must expire, whatever the label said", BinRetention.isExpired(now - 34 * day, now))
    }

    @Test
    fun anItemThatWasNeverBinnedNeverExpires() {
        assertFalse("a live item never expires", BinRetention.isExpired(0L, now))
        assertFalse("a restored item restarts its window", BinRetention.isExpired(now, now))
    }

    @Test
    fun theLabelAndTheShredderAgree() {
        // The reported bug: a label showed "0d left" while the item was still
        // sitting in the bin. The label must read the same rule as the purge.
        val expiredAt = now - 31 * day
        assertEquals(0L, BinRetention.daysLeft(expiredAt, now))
        assertTrue(
            "an item labelled 0d left must be expired",
            BinRetention.isExpired(expiredAt, now),
        )

        val keptAt = now - 3 * day
        assertEquals(27L, BinRetention.daysLeft(keptAt, now))
        assertFalse(BinRetention.isExpired(keptAt, now))
    }

    @Test
    fun theLabelCountsWholeDays() {
        // Half a day in the bin is not a day gone yet.
        assertEquals(30L, BinRetention.daysLeft(now - day / 2, now))
        assertEquals(30L, BinRetention.daysLeft(now - day + 1, now))
        assertEquals(29L, BinRetention.daysLeft(now - day - 1, now))
        assertEquals(1L, BinRetention.daysLeft(now - 29 * day - 1, now))
        assertEquals(0L, BinRetention.daysLeft(now - 30 * day, now))
        assertEquals(0L, BinRetention.daysLeft(now - 60 * day, now))
    }

    @Test
    fun theRetentionIsThirtyDays() {
        assertEquals(30L * day, BinRetention.RETENTION_MILLIS)
        assertEquals(30L, BinRetention.RETENTION_DAYS)
    }
}