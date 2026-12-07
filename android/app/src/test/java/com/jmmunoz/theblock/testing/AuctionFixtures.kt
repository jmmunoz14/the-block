package com.jmmunoz.theblock.testing

import com.jmmunoz.theblock.domain.model.Auction
import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.domain.model.AuctionStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.domain.model.Vehicle
import java.time.Duration
import java.time.Instant

val NOW: Instant = Instant.parse("2026-12-06T12:00:00Z")

fun vehicle(
    id: String = "vehicle-1",
    lot: String = "A-0001",
    year: Int = 2025,
    make: String = "Mazda",
    model: String = "CX-5",
    trim: String = "Turbo",
    bodyStyle: String = "SUV",
) = Vehicle(
    id = id,
    lot = lot,
    vin = "CG2UAF4T8LRBBVWJY",
    year = year,
    make = make,
    model = model,
    trim = trim,
    bodyStyle = bodyStyle,
    exteriorColor = "Blue",
    interiorColor = "Light Grey",
    engine = "2.5L I4",
    transmission = "automatic",
    drivetrain = "FWD",
    fuelType = "gasoline",
    odometerKm = 24_534,
    conditionGrade = 4.0,
    conditionReport = "Very clean vehicle inside and out.",
    damageNotes = emptyList(),
    titleStatus = TitleStatus.Clean,
    city = "Mississauga",
    province = "Ontario",
    sellingDealership = "Highway 7 Auto Sales",
    imageUrls = emptyList(),
)

fun auctionLot(vehicle: Vehicle = vehicle(), auction: Auction = auction()) = AuctionLot(vehicle, auction)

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
