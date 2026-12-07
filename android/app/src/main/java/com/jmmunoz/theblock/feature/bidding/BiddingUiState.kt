package com.jmmunoz.theblock.feature.bidding

import androidx.compose.runtime.Immutable
import com.jmmunoz.theblock.core.format.dollarsOrNull
import com.jmmunoz.theblock.core.format.parseWholeDollars
import com.jmmunoz.theblock.domain.bidding.BidValidation

/** What the bid sheet shows. Validation is recomputed on every change, including expiry. */
@Immutable
data class BidSheetUiState(
    val amountText: String,
    val minimumBid: Long,
    /** One-tap totals, all below Buy Now (D25). Empty when the minimum already reaches Buy Now. */
    val quickAmounts: List<Long>,
    /** Null while the field is empty or not whole dollars. */
    val validation: BidValidation?,
    /** The text isn't plain whole dollars (a decimal, a sign, a separator, too many digits). */
    val isInvalidAmount: Boolean,
    /** From the auction itself, not the amount: an empty or invalid draft still learns that bidding closed. */
    val isAuctionEnded: Boolean,
    /** The last submit failed; cleared when the amount changes. */
    val submitError: BidSubmitError?,
    val isSubmitting: Boolean,
) {
    val amount: Long? get() = parseWholeDollars(amountText).dollarsOrNull

    /** A `MeetsBuyNow` amount can be "submitted": it opens the purchase confirmation instead of bidding. */
    val canSubmit: Boolean
        get() = !isSubmitting && (validation == BidValidation.Valid || validation is BidValidation.MeetsBuyNow)
}

sealed interface BidSubmitError {
    data object Network : BidSubmitError

    /** The server rejected an amount the client thought was valid (e.g. the auction just ended). */
    data class Rejected(val reason: BidValidation) : BidSubmitError
}

@Immutable
data class BuyNowDialogUiState(
    val price: Long,
    /** Opened from a bid at or above Buy Now: dismissing goes back to editing that bid. */
    val fromBidSheet: Boolean,
    val isPurchasing: Boolean,
)
