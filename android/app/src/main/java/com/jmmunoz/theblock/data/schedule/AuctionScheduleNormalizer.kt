package com.jmmunoz.theblock.data.schedule

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Shifts the dataset's fixed `auction_start` values relative to "now" (SPEC §1, D3):
 * every lot has started, and the earliest one ends [FIRST_END_LEAD] from now.
 */
object AuctionScheduleNormalizer {
    val AUCTION_DURATION: Duration = Duration.ofDays(7)
    val FIRST_END_LEAD: Duration = Duration.ofMinutes(10)

    /** Returns each start's `endsAt`, in the same order as [starts]. */
    fun normalizeEndTimes(starts: List<LocalDateTime>, now: Instant): List<Instant> {
        // Treated as UTC: only the spacing matters, and UTC has no DST shifts.
        val startInstants = starts.map { it.toInstant(ZoneOffset.UTC) }
        val earliest = startInstants.minOrNull() ?: return emptyList()
        val offset = Duration.between(earliest + AUCTION_DURATION, now + FIRST_END_LEAD)
        return startInstants.map { it + offset + AUCTION_DURATION }
    }
}
