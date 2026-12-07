package com.jmmunoz.theblock.feature.inventory

import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.domain.model.AuctionStatus
import java.io.Serializable

/**
 * What the buyer narrowed the inventory to. Prices are whole dollars, and both bounds are inclusive.
 * `Serializable` so the whole object fits under one `SavedStateHandle` key (D20).
 */
data class InventoryFilters(
    val query: String = "",
    val make: String? = null,
    val model: String? = null,
    val bodyStyle: String? = null,
    val minPrice: Long? = null,
    val maxPrice: Long? = null,
    val sort: InventorySort = InventorySort.EndingSoonest,
) : Serializable {

    /** Sort isn't a filter: it never hides a lot, so it doesn't count and "Clear filters" keeps it. */
    val isActive: Boolean
        get() = query.isNotBlank() || make != null || model != null || bodyStyle != null ||
            minPrice != null || maxPrice != null

    private companion object {
        private const val serialVersionUID = 1L
    }
}

enum class InventorySort { EndingSoonest, PriceLowToHigh, PriceHighToLow, NewestYear }

/** Quick budgets, picked from the dataset's price spread. Inclusive bounds that don't overlap. */
enum class PricePreset(val min: Long?, val max: Long?) {
    Under10k(min = null, max = 9_999),
    From10kTo20k(min = 10_000, max = 19_999),
    From20kTo35k(min = 20_000, max = 34_999),
    From35k(min = 35_000, max = null),
    ;

    companion object {
        fun matching(min: Long?, max: Long?): PricePreset? = entries.firstOrNull { it.min == min && it.max == max }
    }
}

enum class PriceRangeValidation { Valid, MinAboveMax }

/** Either bound may be missing; equal bounds are a single exact price. */
fun validatePriceRange(min: Long?, max: Long?): PriceRangeValidation =
    if (min != null && max != null && min > max) PriceRangeValidation.MinAboveMax else PriceRangeValidation.Valid

/** Keeps the lots that match every filter, in the chosen sort order. */
fun List<AuctionLot>.applyFilters(filters: InventoryFilters): List<AuctionLot> {
    val tokens = filters.query.trim().lowercase().split(WHITESPACE).filter { it.isNotEmpty() }
    return filter { lot ->
        val vehicle = lot.vehicle
        (filters.make == null || vehicle.make == filters.make) &&
            (filters.model == null || vehicle.model == filters.model) &&
            (filters.bodyStyle == null || vehicle.bodyStyle == filters.bodyStyle) &&
            (filters.minPrice == null || lot.displayedPrice >= filters.minPrice) &&
            (filters.maxPrice == null || lot.displayedPrice <= filters.maxPrice) &&
            lot.matchesAll(tokens)
    }.sortedWith(filters.sort.comparator())
}

/** Every token must appear in some searchable field, so "2021 civic" narrows instead of widening. */
private fun AuctionLot.matchesAll(tokens: List<String>): Boolean {
    if (tokens.isEmpty()) return true
    val fields = with(vehicle) { listOf(make, model, trim, year.toString(), lot) }.map { it.lowercase() }
    return tokens.all { token -> fields.any { it.contains(token) } }
}

private val WHITESPACE = Regex("\\s+")

/** The price the card shows, so filters and sorts agree with what the buyer sees. It moves with every bid. */
internal val AuctionLot.displayedPrice: Long get() = auction.currentBid ?: auction.startingBid

internal val AuctionLot.isExpired: Boolean get() = auction.status == AuctionStatus.Expired

/** Expired lots can't take bids, so they go last under every sort. Ties break by end time, so the order is stable. */
fun InventorySort.comparator(): Comparator<AuctionLot> = when (this) {
    InventorySort.EndingSoonest -> EndingSoonestOrder
    InventorySort.PriceLowToHigh -> OpenFirst.thenBy { it.displayedPrice }.thenBy { it.auction.endsAt }
    InventorySort.PriceHighToLow -> OpenFirst.thenByDescending { it.displayedPrice }.thenBy { it.auction.endsAt }
    InventorySort.NewestYear -> OpenFirst.thenByDescending { it.vehicle.year }.thenBy { it.auction.endsAt }
}

private val OpenFirst: Comparator<AuctionLot> = compareBy { it.isExpired }

/**
 * Open lots by end time, soonest first; then expired lots, most recently ended first,
 * since a buyer cares more about what just closed than what closed hours ago (D19).
 */
private val EndingSoonestOrder: Comparator<AuctionLot> =
    OpenFirst.thenComparator { a, b ->
        if (a.isExpired) b.auction.endsAt.compareTo(a.auction.endsAt)
        else a.auction.endsAt.compareTo(b.auction.endsAt)
    }
