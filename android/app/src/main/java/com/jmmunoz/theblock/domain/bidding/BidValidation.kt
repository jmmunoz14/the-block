package com.jmmunoz.theblock.domain.bidding

sealed interface BidValidation {
    data object Valid : BidValidation
    data class TooLow(val minimum: Long) : BidValidation
    data object InvalidIncrement : BidValidation
    data object AuctionEnded : BidValidation

    /** The amount reaches Buy Now: offer the purchase instead of placing a bid. */
    data class MeetsBuyNow(val price: Long) : BidValidation
}
