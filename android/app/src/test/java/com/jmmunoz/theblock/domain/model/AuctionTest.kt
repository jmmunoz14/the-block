package com.jmmunoz.theblock.domain.model

import com.jmmunoz.theblock.testing.auction
import org.junit.Assert.assertEquals
import org.junit.Test

class AuctionTest {

    @Test
    fun `minimum next bid is the starting bid when there are no bids`() {
        assertEquals(9_500L, auction(startingBid = 9_500).minimumNextBid)
    }

    @Test
    fun `minimum next bid is the current bid plus 500`() {
        assertEquals(21_500L, auction(startingBid = 20_500, currentBid = 21_000).minimumNextBid)
    }

    @Test
    fun `no reserve price means NoReserve`() {
        assertEquals(ReserveStatus.NoReserve, auction(currentBid = 50_000).reserveStatus)
    }

    @Test
    fun `reserve without bids is not met`() {
        assertEquals(ReserveStatus.NotMet, auction(reservePrice = 29_000).reserveStatus)
    }

    @Test
    fun `current bid below reserve is not met`() {
        assertEquals(
            ReserveStatus.NotMet,
            auction(currentBid = 28_500, reservePrice = 29_000).reserveStatus,
        )
    }

    @Test
    fun `current bid equal to reserve is met`() {
        assertEquals(
            ReserveStatus.Met,
            auction(currentBid = 29_000, reservePrice = 29_000).reserveStatus,
        )
    }
}
