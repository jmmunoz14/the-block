package com.jmmunoz.theblock.feature.inventory

/**
 * Opening a vehicle isn't here: navigation is a plain UI callback, not a ViewModel decision.
 * A `null` selection clears that one filter.
 */
sealed interface InventoryAction {
    data object Retry : InventoryAction
    data class QueryChanged(val query: String) : InventoryAction
    data class MakeSelected(val make: String?) : InventoryAction
    data class ModelSelected(val model: String?) : InventoryAction
    data class BodyStyleSelected(val bodyStyle: String?) : InventoryAction
    data class PriceRangeApplied(val min: Long?, val max: Long?) : InventoryAction
    data class SortSelected(val sort: InventorySort) : InventoryAction

    /** Clears every filter and the search; keeps the sort. */
    data object ClearFilters : InventoryAction
}
