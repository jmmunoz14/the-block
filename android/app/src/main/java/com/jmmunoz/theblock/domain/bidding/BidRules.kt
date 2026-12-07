package com.jmmunoz.theblock.domain.bidding

object BidRules {
    /** Every current bid in the dataset is a multiple of this. */
    const val INCREMENT: Long = 500

    fun minimumNextBid(startingBid: Long, currentBid: Long?): Long =
        if (currentBid == null) startingBid else currentBid + INCREMENT
}
