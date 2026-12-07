package com.jmmunoz.theblock.feature.inventory

/** Opening a vehicle isn't here: navigation is a plain UI callback, not a ViewModel decision. */
sealed interface InventoryAction {
    data object Retry : InventoryAction
}
