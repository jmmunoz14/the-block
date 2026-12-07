package com.jmmunoz.theblock.feature.inventory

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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val repository: AuctionRepository,
    @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    // The repository emits only on load, mutation or expiry, never per second (D4).
    val uiState: StateFlow<InventoryUiState> = repository.lots
        .map { it.toUiState() }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InventoryUiState.Loading)

    init {
        load()
    }

    fun onAction(action: InventoryAction) {
        when (action) {
            InventoryAction.Retry -> load()
        }
    }

    // Clearing the error makes the repository report Loading again, so Retry needs no state of its own.
    private fun load() {
        viewModelScope.launch { repository.loadLots() }
    }
}

/**
 * Open lots by end time, soonest first; then expired lots, most recently ended first,
 * since a buyer cares more about what just closed than what closed hours ago (D19).
 */
internal val EndingSoonest: Comparator<AuctionLot> =
    compareBy<AuctionLot> { it.isExpired }
        .thenComparator { a, b ->
            if (a.isExpired) b.auction.endsAt.compareTo(a.auction.endsAt)
            else a.auction.endsAt.compareTo(b.auction.endsAt)
        }

private fun LotsState.toUiState(): InventoryUiState = when (this) {
    LotsState.Loading -> InventoryUiState.Loading
    is LotsState.Error -> InventoryUiState.Error
    is LotsState.Loaded -> InventoryUiState.Content(
        cards = lots
            .filter { it.auction.status != AuctionStatus.Sold } // Sold lots are delisted (D6).
            .sortedWith(EndingSoonest)
            .map { it.toCardUiModel() },
    )
}

private val AuctionLot.isExpired: Boolean get() = auction.status == AuctionStatus.Expired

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
