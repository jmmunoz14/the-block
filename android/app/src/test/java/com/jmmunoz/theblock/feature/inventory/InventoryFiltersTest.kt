package com.jmmunoz.theblock.feature.inventory

import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.domain.model.AuctionStatus
import com.jmmunoz.theblock.testing.NOW
import com.jmmunoz.theblock.testing.auction
import com.jmmunoz.theblock.testing.auctionLot
import com.jmmunoz.theblock.testing.vehicle
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryFiltersTest {

    private fun lot(
        id: String,
        lot: String = "A-0001",
        year: Int = 2025,
        make: String = "Mazda",
        model: String = "CX-5",
        trim: String = "Turbo",
        bodyStyle: String = "SUV",
        startingBid: Long = 10_000,
        currentBid: Long? = null,
        endsIn: Duration = Duration.ofHours(1),
        status: AuctionStatus = AuctionStatus.Open,
    ) = auctionLot(
        vehicle = vehicle(id = id, lot = lot, year = year, make = make, model = model, trim = trim, bodyStyle = bodyStyle),
        auction = auction(startingBid = startingBid, currentBid = currentBid, endsAt = NOW + endsIn, status = status),
    )

    private fun List<AuctionLot>.ids(filters: InventoryFilters) = applyFilters(filters).map { it.id }

    /** One lot per displayed price, to probe range bounds. */
    private fun priced(vararg prices: Long) = prices.map { lot(id = it.toString(), currentBid = it) }

    // Search

    private val civic = lot(id = "civic", lot = "B-0042", year = 2021, make = "Honda", model = "Civic", trim = "Sport", bodyStyle = "sedan")
    private val cx5 = lot(id = "cx5", lot = "A-0001", year = 2025, make = "Mazda", model = "CX-5", trim = "Turbo")

    @Test
    fun `query matches make, model, trim, year and lot case-insensitively`() {
        val lots = listOf(civic, cx5)
        assertEquals(listOf("civic"), lots.ids(InventoryFilters(query = "HONDA")))
        assertEquals(listOf("civic"), lots.ids(InventoryFilters(query = "civ")))
        assertEquals(listOf("cx5"), lots.ids(InventoryFilters(query = "turbo")))
        assertEquals(listOf("civic"), lots.ids(InventoryFilters(query = "2021")))
        assertEquals(listOf("civic"), lots.ids(InventoryFilters(query = "b-0042")))
    }

    @Test
    fun `query doesn't match other fields`() {
        assertEquals(emptyList<String>(), listOf(civic, cx5).ids(InventoryFilters(query = "mississauga")))
    }

    @Test
    fun `every query token must match some field`() {
        val lots = listOf(civic, cx5)
        assertEquals(listOf("civic"), lots.ids(InventoryFilters(query = "  2021   civic ")))
        assertEquals(emptyList<String>(), lots.ids(InventoryFilters(query = "2021 turbo")))
    }

    @Test
    fun `blank query matches everything`() {
        assertEquals(2, listOf(civic, cx5).applyFilters(InventoryFilters(query = "   ")).size)
    }

    // Make, model, body style

    @Test
    fun `make filter keeps only that make`() {
        assertEquals(listOf("civic"), listOf(civic, cx5).ids(InventoryFilters(make = "Honda")))
    }

    @Test
    fun `model filter applies within the selected make`() {
        val cx30 = lot(id = "cx30", model = "CX-30")
        val lots = listOf(civic, cx5, cx30)
        assertEquals(listOf("cx30"), lots.ids(InventoryFilters(make = "Mazda", model = "CX-30")))
    }

    @Test
    fun `body style filter keeps only that body style`() {
        assertEquals(listOf("civic"), listOf(civic, cx5).ids(InventoryFilters(bodyStyle = "sedan")))
    }

    // Price

    @Test
    fun `price range is inclusive on both ends`() {
        val lots = priced(9_500, 10_000, 15_000, 20_000, 20_500)
        assertEquals(
            listOf("10000", "15000", "20000"),
            lots.ids(InventoryFilters(minPrice = 10_000, maxPrice = 20_000)).sorted(),
        )
    }

    @Test
    fun `price is the current bid, else the starting bid`() {
        val withBid = lot(id = "bid", startingBid = 5_000, currentBid = 25_000)
        val noBids = lot(id = "start", startingBid = 25_000)
        val cheap = lot(id = "cheap", startingBid = 5_000)
        assertEquals(
            listOf("bid", "start"),
            listOf(withBid, noBids, cheap).ids(InventoryFilters(minPrice = 20_000)).sorted(),
        )
    }

    @Test
    fun `price bounds can be open-ended`() {
        val lots = priced(5_000, 15_000, 50_000)
        assertEquals(listOf("15000", "50000"), lots.ids(InventoryFilters(minPrice = 15_000)).sorted())
        assertEquals(listOf("15000", "5000"), lots.ids(InventoryFilters(maxPrice = 15_000)).sorted())
    }

    @Test
    fun `each preset maps to its bounds`() {
        assertEquals(null to 9_999L, PricePreset.Under10k.min to PricePreset.Under10k.max)
        assertEquals(10_000L to 19_999L, PricePreset.From10kTo20k.min to PricePreset.From10kTo20k.max)
        assertEquals(20_000L to 34_999L, PricePreset.From20kTo35k.min to PricePreset.From20kTo35k.max)
        assertEquals(35_000L to null, PricePreset.From35k.min to PricePreset.From35k.max)
    }

    @Test
    fun `presets are inclusive and don't overlap`() {
        val lots = priced(9_999, 10_000, 19_999, 20_000, 34_999, 35_000)
        fun idsIn(preset: PricePreset) =
            lots.ids(InventoryFilters(minPrice = preset.min, maxPrice = preset.max)).sorted()

        assertEquals(listOf("9999"), idsIn(PricePreset.Under10k))
        assertEquals(listOf("10000", "19999"), idsIn(PricePreset.From10kTo20k))
        assertEquals(listOf("20000", "34999"), idsIn(PricePreset.From20kTo35k))
        assertEquals(listOf("35000"), idsIn(PricePreset.From35k))
    }

    @Test
    fun `a range matches a preset only when both bounds are equal`() {
        assertEquals(PricePreset.From10kTo20k, PricePreset.matching(10_000, 19_999))
        assertNull(PricePreset.matching(10_000, 20_000))
        assertNull(PricePreset.matching(null, null))
    }

    @Test
    fun `validatePriceRange flags a minimum above the maximum`() {
        assertEquals(PriceRangeValidation.MinAboveMax, validatePriceRange(20_000, 10_000))
    }

    @Test
    fun `missing or equal bounds are valid`() {
        assertEquals(PriceRangeValidation.Valid, validatePriceRange(null, null))
        assertEquals(PriceRangeValidation.Valid, validatePriceRange(20_000, null))
        assertEquals(PriceRangeValidation.Valid, validatePriceRange(null, 10_000))
        assertEquals(PriceRangeValidation.Valid, validatePriceRange(15_000, 15_000))
    }

    // Sort

    private val cheapOld = lot(id = "cheapOld", year = 2015, currentBid = 5_000, endsIn = Duration.ofHours(3))
    private val midNew = lot(id = "midNew", year = 2024, currentBid = 15_000, endsIn = Duration.ofHours(1))
    private val pricyMid = lot(id = "pricyMid", year = 2020, currentBid = 40_000, endsIn = Duration.ofHours(2))
    private val openLots = listOf(cheapOld, midNew, pricyMid)

    private fun List<AuctionLot>.sortedIds(sort: InventorySort) = ids(InventoryFilters(sort = sort))

    @Test
    fun `each sort orders open lots by its key`() {
        assertEquals(listOf("midNew", "pricyMid", "cheapOld"), openLots.sortedIds(InventorySort.EndingSoonest))
        assertEquals(listOf("cheapOld", "midNew", "pricyMid"), openLots.sortedIds(InventorySort.PriceLowToHigh))
        assertEquals(listOf("pricyMid", "midNew", "cheapOld"), openLots.sortedIds(InventorySort.PriceHighToLow))
        assertEquals(listOf("midNew", "pricyMid", "cheapOld"), openLots.sortedIds(InventorySort.NewestYear))
    }

    @Test
    fun `expired lots sort last under every sort order`() {
        // Cheapest, newest and pricier than nothing else: it would lead every sort if it were open.
        val expired = lot(id = "expired", year = 2026, currentBid = 1_000, endsIn = Duration.ofHours(-1), status = AuctionStatus.Expired)
        val lots = openLots + expired
        InventorySort.entries.forEach { sort ->
            assertEquals("under $sort", "expired", lots.sortedIds(sort).last())
        }
    }

    @Test
    fun `expired lots under Ending soonest put the most recently ended first`() {
        val endedLongAgo = lot(id = "old", endsIn = Duration.ofHours(-5), status = AuctionStatus.Expired)
        val justEnded = lot(id = "recent", endsIn = Duration.ofMinutes(-1), status = AuctionStatus.Expired)
        assertEquals(
            listOf("midNew", "recent", "old"),
            listOf(endedLongAgo, midNew, justEnded).sortedIds(InventorySort.EndingSoonest),
        )
    }

    @Test
    fun `ties break by end time`() {
        val later = lot(id = "later", year = 2020, currentBid = 10_000, endsIn = Duration.ofHours(5))
        val sooner = lot(id = "sooner", year = 2020, currentBid = 10_000, endsIn = Duration.ofHours(2))
        val lots = listOf(later, sooner)
        listOf(InventorySort.PriceLowToHigh, InventorySort.PriceHighToLow, InventorySort.NewestYear).forEach { sort ->
            assertEquals("under $sort", listOf("sooner", "later"), lots.sortedIds(sort))
        }
    }

    // Active state

    @Test
    fun `sort alone doesn't make the filters active`() {
        assertFalse(InventoryFilters(sort = InventorySort.NewestYear).isActive)
        assertTrue(InventoryFilters(query = "civic").isActive)
        assertTrue(InventoryFilters(maxPrice = 10_000).isActive)
    }
}
