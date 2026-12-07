package com.jmmunoz.theblock.data.mapper

import com.jmmunoz.theblock.data.remote.dto.AuctionJson
import com.jmmunoz.theblock.data.remote.dto.VehicleDto
import com.jmmunoz.theblock.domain.model.Auction
import com.jmmunoz.theblock.domain.model.AuctionStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.domain.model.Vehicle
import com.jmmunoz.theblock.testing.datasetJson
import com.jmmunoz.theblock.testing.lotDto
import com.jmmunoz.theblock.testing.vehicleDto
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuctionLotMapperTest {

    @Test
    fun `maps every vehicle field`() {
        val dto = vehicleDto(id = "id-7", lot = "B-0007", titleStatus = "rebuilt")

        val vehicle = dto.toVehicle()

        assertEquals(
            Vehicle(
                id = "id-7",
                lot = "B-0007",
                vin = "CG2UAF4T8LRBBVWJY",
                year = 2025,
                make = "Mazda",
                model = "CX-5",
                trim = "Turbo",
                bodyStyle = "SUV",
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
                titleStatus = TitleStatus.Rebuilt,
                city = "Mississauga",
                province = "Ontario",
                sellingDealership = "Highway 7 Auto Sales",
                imageUrls = listOf("https://placehold.co/800x600/1a1a2e/eaeaea/png?text=Photo+1"),
            ),
            vehicle,
        )
    }

    @Test
    fun `maps auction fields, end time and version`() {
        val dto = lotDto(
            vehicle = vehicleDto(startingBid = 20_500, currentBid = 21_000, bidCount = 11, reservePrice = 29_000, buyNowPrice = 35_000),
            endsAt = "2026-12-06T12:10:00Z",
            version = 3,
        )

        assertEquals(
            Auction(
                startingBid = 20_500,
                currentBid = 21_000,
                bidCount = 11,
                reservePrice = 29_000,
                buyNowPrice = 35_000,
                endsAt = Instant.parse("2026-12-06T12:10:00Z"),
                status = AuctionStatus.Open,
                version = 3,
            ),
            dto.toAuction(),
        )
    }

    @Test
    fun `lot without bids, reserve or Buy Now maps to nulls and zero bids`() {
        val auction = lotDto(vehicle = vehicleDto(currentBid = null)).toAuction()

        assertNull(auction.currentBid)
        assertEquals(0, auction.bidCount)
        assertNull(auction.reservePrice)
        assertNull(auction.buyNowPrice)
    }

    @Test
    fun `sold lot maps to Sold`() {
        assertEquals(AuctionStatus.Sold, lotDto(sold = true).toAuction().status)
    }

    @Test
    fun `known title statuses map to their values`() {
        assertEquals(TitleStatus.Clean, titleStatusOf("clean"))
        assertEquals(TitleStatus.Rebuilt, titleStatusOf("rebuilt"))
        assertEquals(TitleStatus.Salvage, titleStatusOf("salvage"))
    }

    @Test
    fun `unrecognized title status maps to Unknown`() {
        assertEquals(TitleStatus.Unknown, titleStatusOf("flood"))
        assertEquals(TitleStatus.Unknown, titleStatusOf(""))
    }

    @Test
    fun `placeholder URL gets a png format segment and keeps its query`() {
        assertEquals(
            "https://placehold.co/800x600/1a1a2e/eaeaea/png?text=2025+Mazda+CX-5+Photo+1",
            toPngImageUrl("https://placehold.co/800x600/1a1a2e/eaeaea?text=2025+Mazda+CX-5+Photo+1"),
        )
    }

    @Test
    fun `placeholder URL with only a size gets a png format segment`() {
        assertEquals("https://placehold.co/600x400/png", toPngImageUrl("https://placehold.co/600x400"))
    }

    @Test
    fun `placeholder URL that already names a format is unchanged`() {
        listOf(
            "https://placehold.co/600x400/000000/FFFFFF/png?text=A",
            "https://placehold.co/600x400/jpg",
            "https://placehold.co/600x400.webp",
        ).forEach { assertEquals(it, toPngImageUrl(it)) }
    }

    @Test
    fun `non-placeholder and malformed URLs are unchanged`() {
        listOf(
            "https://images.example.com/cars/1.jpg",
            "not a url",
        ).forEach { assertEquals(it, toPngImageUrl(it)) }
    }

    @Test
    fun `every record in the dataset decodes and maps`() {
        val dtos = AuctionJson.decodeFromString<List<VehicleDto>>(datasetJson())

        val lots = dtos.map { lotDto(vehicle = it).toDomain() }

        assertEquals(200, lots.size)
        assertTrue(lots.none { it.vehicle.titleStatus == TitleStatus.Unknown })
        assertTrue(lots.flatMap { it.vehicle.imageUrls }.all { "/png?" in it })
        val d0042 = lots.single { it.vehicle.lot == "D-0042" }.auction
        assertEquals(33_000L, d0042.minimumNextBid)
        assertEquals(33_000L, d0042.buyNowPrice)
    }
}
