package com.jmmunoz.theblock.testing

import com.jmmunoz.theblock.data.remote.dto.AuctionJson
import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import com.jmmunoz.theblock.data.remote.dto.VehicleDto
import kotlinx.serialization.encodeToString

fun vehicleDto(
    id: String = "vehicle-1",
    lot: String = "A-0001",
    auctionStart: String = "2026-03-31T09:00:00",
    startingBid: Long = 10_000,
    currentBid: Long? = null,
    bidCount: Int = if (currentBid == null) 0 else 1,
    reservePrice: Long? = null,
    buyNowPrice: Long? = null,
    titleStatus: String = "clean",
    images: List<String> = listOf("https://placehold.co/800x600/1a1a2e/eaeaea?text=Photo+1"),
    year: Int = 2025,
    make: String = "Mazda",
    model: String = "CX-5",
    trim: String = "Turbo",
    bodyStyle: String = "SUV",
) = VehicleDto(
    id = id,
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
    odometerKm = 24_534,
    fuelType = "gasoline",
    conditionGrade = 4.0,
    conditionReport = "Very clean vehicle inside and out.",
    damageNotes = emptyList(),
    titleStatus = titleStatus,
    province = "Ontario",
    city = "Mississauga",
    auctionStart = auctionStart,
    startingBid = startingBid,
    reservePrice = reservePrice,
    buyNowPrice = buyNowPrice,
    images = images,
    sellingDealership = "Highway 7 Auto Sales",
    lot = lot,
    currentBid = currentBid,
    bidCount = bidCount,
)

fun lotDto(
    vehicle: VehicleDto = vehicleDto(),
    endsAt: String = "2026-12-06T13:00:00Z",
    sold: Boolean = false,
    version: Long = 0,
) = AuctionLotDto(vehicle = vehicle, endsAt = endsAt, sold = sold, version = version)

/** The seed JSON a [com.jmmunoz.theblock.data.remote.FakeAuctionApi] reads, built from fixtures. */
fun seedJson(vararg vehicles: VehicleDto): String = AuctionJson.encodeToString(vehicles.toList())

/** `data/vehicles.json`, on the unit-test classpath through the `test` resources source set. */
fun datasetJson(): String =
    checkNotNull(AuctionFixturesAnchor::class.java.classLoader?.getResource("vehicles.json")) {
        "vehicles.json is not on the test classpath"
    }.readText()

private object AuctionFixturesAnchor
