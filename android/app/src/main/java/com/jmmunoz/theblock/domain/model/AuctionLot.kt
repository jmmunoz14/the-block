package com.jmmunoz.theblock.domain.model

data class AuctionLot(
    val vehicle: Vehicle,
    val auction: Auction,
) {
    val id: String get() = vehicle.id
}
