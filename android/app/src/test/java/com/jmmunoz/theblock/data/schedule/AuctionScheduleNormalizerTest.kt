package com.jmmunoz.theblock.data.schedule

import com.jmmunoz.theblock.data.schedule.AuctionScheduleNormalizer.AUCTION_DURATION
import com.jmmunoz.theblock.data.schedule.AuctionScheduleNormalizer.normalizeEndTimes
import com.jmmunoz.theblock.testing.NOW
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuctionScheduleNormalizerTest {

    // The dataset's real range: earliest Mar 31 09:00, latest Apr 6 20:00, given out of order.
    private val datasetStarts = listOf(
        LocalDateTime.parse("2026-04-05T19:00:00"),
        LocalDateTime.parse("2026-03-31T09:00:00"),
        LocalDateTime.parse("2026-04-06T20:00:00"),
        LocalDateTime.parse("2026-03-31T17:00:00"),
    )

    @Test
    fun `earliest lot ends exactly 10 minutes after now`() {
        val endsAt = normalizeEndTimes(datasetStarts, NOW)

        assertEquals(NOW + Duration.ofMinutes(10), endsAt[1])
        assertEquals(endsAt[1], endsAt.min())
    }

    @Test
    fun `every lot has already started`() {
        val endsAt = normalizeEndTimes(datasetStarts, NOW)

        endsAt.forEach { assertTrue("$it started after now", !(it - AUCTION_DURATION).isAfter(NOW)) }
    }

    @Test
    fun `relative order and spacing between lots are kept`() {
        val endsAt = normalizeEndTimes(datasetStarts, NOW)

        for (i in datasetStarts.indices) {
            assertEquals(
                Duration.between(datasetStarts[1], datasetStarts[i]),
                Duration.between(endsAt[1], endsAt[i]),
            )
        }
    }

    @Test
    fun `end times roll over from December into January`() {
        val now = Instant.parse("2026-12-31T23:55:00Z")
        val starts = listOf(
            LocalDateTime.parse("2026-03-31T09:00:00"),
            LocalDateTime.parse("2026-03-31T14:00:00"),
        )

        val endsAt = normalizeEndTimes(starts, now)

        assertEquals(Instant.parse("2027-01-01T00:05:00Z"), endsAt[0])
        assertEquals(Instant.parse("2027-01-01T05:05:00Z"), endsAt[1])
    }

    @Test
    fun `spacing stays exact across a daylight saving change`() {
        // North American clocks spring forward at 02:00 on 2026-03-08; starts are treated as UTC.
        val starts = listOf(
            LocalDateTime.parse("2026-03-08T01:00:00"),
            LocalDateTime.parse("2026-03-08T03:00:00"),
        )

        val endsAt = normalizeEndTimes(starts, NOW)

        assertEquals(Duration.ofHours(2), Duration.between(endsAt[0], endsAt[1]))
    }

    @Test
    fun `no starts produce no end times`() {
        assertEquals(emptyList<Instant>(), normalizeEndTimes(emptyList(), NOW))
    }
}
