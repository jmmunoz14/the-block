package com.jmmunoz.theblock.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jmmunoz.theblock.core.di.DefaultDispatcher
import com.jmmunoz.theblock.data.repository.AuctionRepository
import com.jmmunoz.theblock.data.repository.LotsState
import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.domain.model.AuctionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val repository: AuctionRepository,
    private val savedStateHandle: SavedStateHandle,
    @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    // One key for the whole filter object, so a change like "new make, so clear the model" is one write (D20).
    private val filters: StateFlow<InventoryFilters> =
        savedStateHandle.getStateFlow(KEY_FILTERS, InventoryFilters())

    // The repository emits only on load, mutation or expiry, never per second (D4). Filtering 200 lots
    // is cheap, but it stays off the main thread like all list work.
    private val filteredState = combine(repository.lots, filters) { lots, filters -> lots.toUiState(filters) }
        .flowOn(defaultDispatcher)

    // The search text skips the hop above, so the field always shows what was just typed.
    val uiState: StateFlow<InventoryUiState> = combine(filteredState, filters) { state, live ->
        if (state is InventoryUiState.Content) state.copy(searchText = live.query) else state
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InventoryUiState.Loading)

    init {
        load()
    }

    fun onAction(action: InventoryAction) {
        when (action) {
            InventoryAction.Retry -> load()
            is InventoryAction.QueryChanged -> updateFilters { copy(query = action.query) }
            // Models belong to a make, so a different make clears the model.
            is InventoryAction.MakeSelected -> updateFilters {
                if (action.make == make) this else copy(make = action.make, model = null)
            }
            is InventoryAction.ModelSelected -> updateFilters { copy(model = action.model) }
            is InventoryAction.BodyStyleSelected -> updateFilters { copy(bodyStyle = action.bodyStyle) }
            is InventoryAction.PriceRangeApplied -> updateFilters { copy(minPrice = action.min, maxPrice = action.max) }
            is InventoryAction.SortSelected -> updateFilters { copy(sort = action.sort) }
            InventoryAction.ClearFilters -> updateFilters { InventoryFilters(sort = sort) }
        }
    }

    // Runs on the main thread only, so read-then-write can't race.
    private inline fun updateFilters(transform: InventoryFilters.() -> InventoryFilters) {
        savedStateHandle[KEY_FILTERS] = filters.value.transform()
    }

    // Clearing the error makes the repository report Loading again, so Retry needs no state of its own.
    private fun load() {
        viewModelScope.launch { repository.loadLots() }
    }

    internal companion object {
        const val KEY_FILTERS = "inventory_filters"
    }
}

private fun LotsState.toUiState(filters: InventoryFilters): InventoryUiState = when (this) {
    LotsState.Loading -> InventoryUiState.Loading
    is LotsState.Error -> InventoryUiState.Error
    is LotsState.Loaded -> {
        val listed = lots.filter { it.auction.status != AuctionStatus.Sold } // Sold lots are delisted (D6).
        InventoryUiState.Content(
            cards = listed.applyFilters(filters).map { it.toCardUiModel() },
            filters = filters,
            options = listed.filterOptions(selectedMake = filters.make),
            totalListed = listed.size,
        )
    }
}

private fun List<AuctionLot>.filterOptions(selectedMake: String?) = FilterOptions(
    makes = map { it.vehicle.make }.distinct().sorted(),
    models = if (selectedMake == null) {
        emptyList()
    } else {
        filter { it.vehicle.make == selectedMake }.map { it.vehicle.model }.distinct().sorted()
    },
    bodyStyles = map { it.vehicle.bodyStyle }.distinct().sorted(),
)

private fun AuctionLot.toCardUiModel() = VehicleCardUiModel(
    id = id,
    title = listOf(vehicle.year.toString(), vehicle.make, vehicle.model, vehicle.trim)
        .filter { it.isNotBlank() }
        .joinToString(" "),
    imageUrl = vehicle.imageUrls.firstOrNull(),
    odometerKm = vehicle.odometerKm,
    location = "${vehicle.city}, ${vehicle.province}",
    currentBid = auction.currentBid,
    startingBid = auction.startingBid,
    bidCount = auction.bidCount,
    endsAt = auction.endsAt,
    isExpired = isExpired,
    reserveStatus = auction.reserveStatus,
    titleStatus = vehicle.titleStatus,
)
