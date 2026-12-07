package com.jmmunoz.theblock.feature.inventory

import androidx.compose.runtime.Immutable
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import java.time.Instant

sealed interface InventoryUiState {
    data object Loading : InventoryUiState

    /** The cause isn't shown: buyers get one message and a Retry. */
    data object Error : InventoryUiState

    @Immutable
    data class Content(
        /** Lots matching [filters], already sorted. */
        val cards: List<VehicleCardUiModel>,
        /** The filters that produced [cards]. */
        val filters: InventoryFilters = InventoryFilters(),
        /**
         * What the search field shows. It comes straight from saved state, without the thread hop the
         * filtering takes, so fast typing never sees a stale value (and the cursor doesn't jump).
         */
        val searchText: String = filters.query,
        val options: FilterOptions = FilterOptions.Empty,
        /** Every listed lot, before filtering: tells "nothing listed" apart from "no matches". */
        val totalListed: Int = cards.size,
    ) : InventoryUiState
}

/** Choices for the filter menus, taken from every listed lot so picking one never hides the others. */
@Immutable
data class FilterOptions(
    val makes: List<String>,
    /** Only the selected make's models; empty until a make is chosen. */
    val models: List<String>,
    val bodyStyles: List<String>,
) {
    companion object {
        val Empty = FilterOptions(makes = emptyList(), models = emptyList(), bodyStyles = emptyList())
    }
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
