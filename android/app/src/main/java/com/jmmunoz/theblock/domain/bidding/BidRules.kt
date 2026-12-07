package com.jmmunoz.theblock.domain.bidding

object BidRules {
    /** Every current bid in the dataset is a multiple of this. */
    const val INCREMENT: Long = 500

    /** Steps above the minimum offered as one-tap amounts in the bid sheet (D25). */
    private val QUICK_STEPS = listOf(0L, 500L, 1_000L, 2_500L)

    fun minimumNextBid(startingBid: Long, currentBid: Long?): Long =
        if (currentBid == null) startingBid else currentBid + INCREMENT

    /**
     * Absolute amounts the buyer can pick with one tap: the minimum, then the minimum plus each step.
     * Amounts at or above [buyNowPrice] are left out, because they would be a purchase, not a bid (D6).
     */
    fun quickBidAmounts(minimum: Long, buyNowPrice: Long?): List<Long> =
        QUICK_STEPS.map { minimum + it }.filter { buyNowPrice == null || it < buyNowPrice }
}
