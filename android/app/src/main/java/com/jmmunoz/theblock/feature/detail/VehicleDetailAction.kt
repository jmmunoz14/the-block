package com.jmmunoz.theblock.feature.detail

sealed interface VehicleDetailAction {
    data object Retry : VehicleDetailAction

    data object OpenBidSheet : VehicleDetailAction
    data object DismissBidSheet : VehicleDetailAction
    data class BidAmountChanged(val text: String) : VehicleDetailAction
    data class QuickAmountSelected(val amount: Long) : VehicleDetailAction

    /** Places the bid, or opens the Buy Now confirmation when the amount reaches Buy Now. */
    data object SubmitBid : VehicleDetailAction

    data object OpenBuyNow : VehicleDetailAction
    data object ConfirmBuyNow : VehicleDetailAction

    /** Cancel, or Edit bid: closes only the dialog, so an open bid sheet keeps its amount. */
    data object DismissBuyNow : VehicleDetailAction
}
