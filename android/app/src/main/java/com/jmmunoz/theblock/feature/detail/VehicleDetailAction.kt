package com.jmmunoz.theblock.feature.detail

sealed interface VehicleDetailAction {
    data object Retry : VehicleDetailAction
}
