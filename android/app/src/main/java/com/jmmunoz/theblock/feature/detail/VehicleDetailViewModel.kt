package com.jmmunoz.theblock.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jmmunoz.theblock.VehicleDetailDestination
import com.jmmunoz.theblock.data.repository.AuctionRepository
import com.jmmunoz.theblock.data.repository.LotsState
import com.jmmunoz.theblock.domain.model.AuctionLot
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class VehicleDetailViewModel internal constructor(
    private val vehicleId: String,
    private val repository: AuctionRepository,
) : ViewModel() {

    // `toRoute` needs a real Bundle, so JVM tests pass the id through the primary constructor instead.
    @Inject
    constructor(savedStateHandle: SavedStateHandle, repository: AuctionRepository) :
        this(savedStateHandle.toRoute<VehicleDetailDestination>().vehicleId, repository)

    // Reads the whole lots state, not one lot, so Loading, Error and NotFound stay distinct. The repository
    // emits only on load, mutation or expiry (D4), so finding one lot in 200 per emission is cheap.
    val uiState: StateFlow<VehicleDetailUiState> = repository.lots
        .map { it.toDetailState(vehicleId) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VehicleDetailUiState.Loading)

    init {
        // Coming from the list, the lots are already loaded. After process death this screen can be the
        // first one restored, so it loads them itself (D22).
        if (repository.lots.value !is LotsState.Loaded) load()
    }

    fun onAction(action: VehicleDetailAction) {
        when (action) {
            VehicleDetailAction.Retry -> load()
        }
    }

    private fun load() {
        viewModelScope.launch { repository.loadLots() }
    }
}

private fun LotsState.toDetailState(vehicleId: String): VehicleDetailUiState = when (this) {
    LotsState.Loading -> VehicleDetailUiState.Loading
    is LotsState.Error -> VehicleDetailUiState.Error
    is LotsState.Loaded -> lots.find { it.id == vehicleId }?.toContent() ?: VehicleDetailUiState.NotFound
}

private fun AuctionLot.toContent() = VehicleDetailUiState.Content(
    vehicle = VehicleDetailUiModel(
        id = id,
        title = vehicle.displayTitle,
        lot = vehicle.lot,
        vin = vehicle.vin,
        imageUrls = vehicle.imageUrls,
        engine = vehicle.engine,
        transmission = vehicle.transmission,
        drivetrain = vehicle.drivetrain,
        fuelType = vehicle.fuelType,
        odometerKm = vehicle.odometerKm,
        exteriorColor = vehicle.exteriorColor,
        interiorColor = vehicle.interiorColor,
        bodyStyle = vehicle.bodyStyle,
        conditionGrade = vehicle.conditionGrade,
        conditionReport = vehicle.conditionReport,
        damageNotes = vehicle.damageNotes,
        titleStatus = vehicle.titleStatus,
        dealership = vehicle.sellingDealership,
        location = "${vehicle.city}, ${vehicle.province}",
    ),
    auction = AuctionPanelUiModel(
        currentBid = auction.currentBid,
        startingBid = auction.startingBid,
        bidCount = auction.bidCount,
        endsAt = auction.endsAt,
        reserveStatus = auction.reserveStatus,
        buyNowPrice = auction.buyNowPrice,
        outcome = auction.outcome,
    ),
)
