package com.jmmunoz.theblock.feature.inventory

import androidx.compose.runtime.Immutable
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import java.time.Instant

sealed interface InventoryUiState {
    data object Loading : InventoryUiState

    /** The cause isn't shown: buyers get one message and a Retry. */
    data object Error : InventoryUiState

    /** Listed lots, already sorted. Empty means nothing is listed. */
    @Immutable
    data class Content(val cards: List<VehicleCardUiModel>) : InventoryUiState
}

/** What a card shows, as typed values. Formatting happens in the UI, through `core/format`. */
@Immutable
data class VehicleCardUiModel(
    val id: String,
    val title: String,
    val imageUrl: String?,
    val odometerKm: Int,
    val location: String,
    /** Null when there are no bids; the card then shows [startingBid]. */
    val currentBid: Long?,
    val startingBid: Long,
    val bidCount: Int,
    val endsAt: Instant,
    val isExpired: Boolean,
    val reserveStatus: ReserveStatus,
    val titleStatus: TitleStatus,
)
