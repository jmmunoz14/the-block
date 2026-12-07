package com.jmmunoz.theblock.data.remote

import com.jmmunoz.theblock.domain.bidding.BidValidation

sealed class AuctionApiException(message: String) : Exception(message) {
    class BidRejected(val reason: BidValidation) : AuctionApiException("Bid rejected: $reason")

    /** Sold, ended, without a Buy Now price, or unknown. */
    class NotAvailable(lotId: String) : AuctionApiException("Lot $lotId is no longer available")
}
