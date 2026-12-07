package com.jmmunoz.theblock.domain.model

import com.jmmunoz.theblock.domain.bidding.BidRules
import java.time.Instant

/** The live, changing part of a lot. Money is whole dollars. */
data class Auction(
    val startingBid: Long,
    val currentBid: Long?,
    val bidCount: Int,
    /** Kept only to derive [reserveStatus]; the amount is never shown to buyers. */
    val reservePrice: Long?,
    val buyNowPrice: Long?,
    val endsAt: Instant,
    val status: AuctionStatus,
    /** Incremented by the server on every mutation, so stale responses can be discarded. */
    val version: Long,
) {
    val minimumNextBid: Long
        get() = BidRules.minimumNextBid(startingBid, currentBid)

    val reserveStatus: ReserveStatus
        get() = when {
            reservePrice == null -> ReserveStatus.NoReserve
            currentBid != null && currentBid >= reservePrice -> ReserveStatus.Met
            else -> ReserveStatus.NotMet
        }

    /** Checks the clock as well as [status], which may not have caught up with [endsAt] yet. */
    fun isOpenAt(now: Instant): Boolean = status == AuctionStatus.Open && now.isBefore(endsAt)
}

enum class AuctionStatus {
    Open,

    /** The timer reached zero. Stays listed. */
    Expired,

    /** Bought with Buy Now. Delisted from the inventory but still observable by id. */
    Sold,
}

enum class ReserveStatus { NoReserve, NotMet, Met }
