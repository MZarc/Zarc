package com.zarc.vault.gallery

/**
 * The 30-day retention rule of the recycle bins.
 *
 * The rule lives in its own object so it can be tested without a device: it
 * is pure arithmetic on two timestamps, and the bins of the normal area and
 * of the private area must apply exactly the same rule - a bug that only
 * existed in one of them is how items came to sit in a bin with a "0 days
 * left" tag on them.
 *
 * An item expires when it has been in the bin for **at least** 30 full days,
 * which is what both the shredder and the "days left" label read.
 */
object BinRetention {

    /** The retention of the recycle bins. */
    const val RETENTION_MILLIS: Long = 30L * 24 * 60 * 60 * 1000L

    /**
     * Whether a binned item must be shredded.
     *
     * An item that was never binned (`deletedAt == 0`) never expires, and a
     * fresh timestamp is kept inside its window.
     */
    fun isExpired(deletedAt: Long, now: Long): Boolean =
        deletedAt > 0L && now - deletedAt >= RETENTION_MILLIS

    /** The whole days an item has been in the bin; used by the countdown label. */
    fun daysInBin(deletedAt: Long, now: Long): Long =
        if (deletedAt <= 0L) 0L else (now - deletedAt) / (24L * 60 * 60 * 1000L)

    /** The days an item has left, floored at zero, matching [isExpired]. */
    fun daysLeft(deletedAt: Long, now: Long): Long =
        if (deletedAt <= 0L) RETENTION_DAYS
        else (RETENTION_DAYS - daysInBin(deletedAt, now)).coerceAtLeast(0L)

    /** The retention in whole days. */
    const val RETENTION_DAYS: Long = 30L
}