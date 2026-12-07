package com.jmmunoz.theblock.domain.model

import com.jmmunoz.theblock.testing.auction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun `open auction has no outcome`() {
        assertNull(auction(currentBid = 21_000, reservePrice = 20_000).outcome)
    }

    @Test
    fun `sold auction was bought with Buy Now`() {
        assertEquals(
            AuctionOutcome.BoughtWithBuyNow,
            auction(currentBid = 21_000, buyNowPrice = 30_000, status = AuctionStatus.Sold).outcome,
        )
    }

    @Test
    fun `expired auction without bids ended with no bids, reserve or not`() {
        assertEquals(AuctionOutcome.NoBids, auction(status = AuctionStatus.Expired).outcome)
        assertEquals(AuctionOutcome.NoBids, auction(reservePrice = 20_000, status = AuctionStatus.Expired).outcome)
    }

    @Test
    fun `expired auction with the highest bid below reserve did not meet the reserve`() {
        assertEquals(
            AuctionOutcome.ReserveNotMet,
            auction(currentBid = 19_500, reservePrice = 20_000, status = AuctionStatus.Expired).outcome,
        )
    }

    @Test
    fun `expired auction with the reserve met or no reserve was won by the highest bid`() {
        assertEquals(
            AuctionOutcome.WonByHighestBid,
            auction(currentBid = 20_000, reservePrice = 20_000, status = AuctionStatus.Expired).outcome,
        )
        assertEquals(
            AuctionOutcome.WonByHighestBid,
            auction(currentBid = 12_000, status = AuctionStatus.Expired).outcome,
        )
    }
}
