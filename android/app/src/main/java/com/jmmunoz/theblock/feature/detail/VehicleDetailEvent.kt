package com.jmmunoz.theblock.feature.detail

/** One-off messages the ViewModel decides on after a bid or purchase completes. */
sealed interface VehicleDetailEvent {
    data class BidPlaced(val amount: Long) : VehicleDetailEvent

    data object PurchaseNotAvailable : VehicleDetailEvent

    data object PurchaseNetworkError : VehicleDetailEvent
}
