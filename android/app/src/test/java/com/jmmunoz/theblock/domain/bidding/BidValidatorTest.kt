package com.jmmunoz.theblock.domain.bidding

import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.domain.model.AuctionStatus
import com.jmmunoz.theblock.testing.NOW
import com.jmmunoz.theblock.testing.auction
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class BidValidatorTest {

    private fun validatorAt(now: Instant = NOW) = BidValidator(Clock { now })

    private val validator = validatorAt()

    @Test
    fun `bid equal to starting bid is valid when there are no bids`() {
        assertEquals(BidValidation.Valid, validator.validate(auction(startingBid = 9_500), 9_500))
    }

    @Test
    fun `bid below starting bid returns TooLow with starting bid when there are no bids`() {
        assertEquals(
            BidValidation.TooLow(9_500),
            validator.validate(auction(startingBid = 9_500), 9_000),
        )
    }

    @Test
    fun `bid below minimum returns TooLow with minimum amount`() {
        assertEquals(
            BidValidation.TooLow(21_500),
            validator.validate(auction(currentBid = 21_000), 21_000),
        )
    }

    @Test
    fun `bid equal to minimum is valid`() {
        assertEquals(BidValidation.Valid, validator.validate(auction(currentBid = 21_000), 21_500))
    }

    @Test
    fun `zero or negative bid returns TooLow`() {
        val lot = auction(startingBid = 9_500)
        assertEquals(BidValidation.TooLow(9_500), validator.validate(lot, 0))
        assertEquals(BidValidation.TooLow(9_500), validator.validate(lot, -500))
    }

    @Test
    fun `bid above minimum that is not a multiple of 500 returns InvalidIncrement`() {
        assertEquals(
            BidValidation.InvalidIncrement,
            validator.validate(auction(currentBid = 21_000), 21_750),
        )
    }

    @Test
    fun `bid just below Buy Now is valid`() {
        assertEquals(
            BidValidation.Valid,
            validator.validate(auction(currentBid = 21_000, buyNowPrice = 30_000), 29_500),
        )
    }

    @Test
    fun `bid exactly at Buy Now returns MeetsBuyNow`() {
        assertEquals(
            BidValidation.MeetsBuyNow(30_000),
            validator.validate(auction(currentBid = 21_000, buyNowPrice = 30_000), 30_000),
        )
    }

    @Test
    fun `bid above Buy Now returns MeetsBuyNow with the Buy Now price`() {
        assertEquals(
            BidValidation.MeetsBuyNow(30_000),
            validator.validate(auction(currentBid = 21_000, buyNowPrice = 30_000), 35_000),
        )
    }

    @Test
    fun `bid above Buy Now that is not a multiple of 500 still returns MeetsBuyNow`() {
        assertEquals(
            BidValidation.MeetsBuyNow(30_000),
            validator.validate(auction(currentBid = 21_000, buyNowPrice = 30_000), 30_250),
        )
    }

    @Test
    fun `large bid without a Buy Now price is valid`() {
        assertEquals(
            BidValidation.Valid,
            validator.validate(auction(currentBid = 21_000), 1_000_000),
        )
    }

    @Test
    fun `bid after the auction ends returns AuctionEnded`() {
        val lot = auction(currentBid = 21_000, endsAt = NOW.minusSeconds(1))
        assertEquals(BidValidation.AuctionEnded, validator.validate(lot, 21_500))
    }

    @Test
    fun `bid at exactly the end time returns AuctionEnded`() {
        val lot = auction(currentBid = 21_000, endsAt = NOW)
        assertEquals(BidValidation.AuctionEnded, validator.validate(lot, 21_500))
    }

    @Test
    fun `bid on a sold lot returns AuctionEnded`() {
        val lot = auction(currentBid = 21_000, status = AuctionStatus.Sold)
        assertEquals(BidValidation.AuctionEnded, validator.validate(lot, 21_500))
    }

    @Test
    fun `bid on an expired lot returns AuctionEnded even if the clock says it is still open`() {
        val lot = auction(currentBid = 21_000, status = AuctionStatus.Expired)
        assertEquals(BidValidation.AuctionEnded, validator.validate(lot, 21_500))
    }

    @Test
    fun `ended auction takes priority over TooLow`() {
        val lot = auction(currentBid = 21_000, endsAt = NOW.minusSeconds(1))
        assertEquals(BidValidation.AuctionEnded, validator.validate(lot, 100))
    }

    @Test
    fun `D-0042 minimum bid equals Buy Now so the minimum bid is a purchase`() {
        // Values from lot D-0042 in data/vehicles.json.
        val lot = auction(startingBid = 17_000, currentBid = 32_500, bidCount = 9, buyNowPrice = 33_000)

        assertEquals(33_000L, lot.minimumNextBid)
        assertEquals(BidValidation.MeetsBuyNow(33_000), validator.validate(lot, 33_000))
        assertEquals(BidValidation.TooLow(33_000), validator.validate(lot, 32_500))
    }
}
