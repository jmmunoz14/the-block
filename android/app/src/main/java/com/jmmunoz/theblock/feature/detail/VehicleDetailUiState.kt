package com.jmmunoz.theblock.feature.detail

import androidx.compose.runtime.Immutable
import com.jmmunoz.theblock.domain.model.AuctionOutcome
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.bidding.BidSheetUiState
import com.jmmunoz.theblock.feature.bidding.BuyNowDialogUiState
import java.time.Instant

sealed interface VehicleDetailUiState {
    data object Loading : VehicleDetailUiState

    /** The lots couldn't be loaded. The cause isn't shown: buyers get one message and a Retry. */
    data object Error : VehicleDetailUiState

    /** The lots are loaded, but none has this id. */
    data object NotFound : VehicleDetailUiState

    @Immutable
    data class Content(
        val vehicle: VehicleDetailUiModel,
        val auction: AuctionPanelUiModel,
        /** Null when the bid sheet is closed. */
        val bidSheet: BidSheetUiState? = null,
        /** Null when the Buy Now confirmation is closed. */
        val buyNowDialog: BuyNowDialogUiState? = null,
    ) : VehicleDetailUiState
}

/** The parts of the lot that don't change, as typed values. Formatting happens in the UI, through `core/format`. */
@Immutable
data class VehicleDetailUiModel(
    val id: String,
    val title: String,
    val lot: String,
    val vin: String,
    val imageUrls: List<String>,
    val engine: String,
    val transmission: String,
    val drivetrain: String,
    val fuelType: String,
    val odometerKm: Int,
    val exteriorColor: String,
    val interiorColor: String,
    val bodyStyle: String,
    /** Out of 5. */
    val conditionGrade: Double,
    val conditionReport: String,
    val damageNotes: List<String>,
    val titleStatus: TitleStatus,
    val dealership: String,
    val location: String,
)

/** What the pinned auction panel shows. */
@Immutable
data class AuctionPanelUiModel(
    /** Null when there are no bids; the panel then shows [startingBid]. */
    val currentBid: Long?,
    val startingBid: Long,
    val bidCount: Int,
    val endsAt: Instant,
    val reserveStatus: ReserveStatus,
    val buyNowPrice: Long?,
    /** Null while the auction is open. */
    val outcome: AuctionOutcome?,
) {
    val isOpen: Boolean get() = outcome == null
}
