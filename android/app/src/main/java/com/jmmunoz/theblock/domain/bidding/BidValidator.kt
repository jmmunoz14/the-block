package com.jmmunoz.theblock.domain.bidding

import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.domain.model.Auction
import com.jmmunoz.theblock.domain.model.AuctionStatus
import javax.inject.Inject

/**
 * Bid rules from SPEC §1. Used by the UI for instant feedback and re-run by the
 * server as the authority.
 */
class BidValidator @Inject constructor(
    private val clock: Clock,
) {
    fun validate(auction: Auction, amount: Long): BidValidation {
        // Checks the clock too, so a bid is rejected even before the repository's status catches up.
        if (auction.status != AuctionStatus.Open || !clock.now().isBefore(auction.endsAt)) {
            return BidValidation.AuctionEnded
        }
        val minimum = auction.minimumNextBid
        if (amount < minimum) return BidValidation.TooLow(minimum)

        // Before the increment check: a buyer willing to pay at least Buy Now gets the purchase offer.
        val buyNow = auction.buyNowPrice
        if (buyNow != null && amount >= buyNow) return BidValidation.MeetsBuyNow(buyNow)

        if (amount % BidRules.INCREMENT != 0L) return BidValidation.InvalidIncrement
        return BidValidation.Valid
    }
}
