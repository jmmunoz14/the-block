package com.jmmunoz.theblock.testing

import com.jmmunoz.theblock.domain.model.Auction
import com.jmmunoz.theblock.domain.model.AuctionStatus
import java.time.Duration
import java.time.Instant

val NOW: Instant = Instant.parse("2026-12-06T12:00:00Z")

fun auction(
    startingBid: Long = 10_000,
    currentBid: Long? = null,
    bidCount: Int = if (currentBid == null) 0 else 1,
    reservePrice: Long? = null,
    buyNowPrice: Long? = null,
    endsAt: Instant = NOW + Duration.ofHours(1),
    status: AuctionStatus = AuctionStatus.Open,
    version: Long = 0,
) = Auction(
    startingBid = startingBid,
    currentBid = currentBid,
    bidCount = bidCount,
    reservePrice = reservePrice,
    buyNowPrice = buyNowPrice,
    endsAt = endsAt,
    status = status,
    version = version,
)
