package com.jmmunoz.theblock

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jmmunoz.theblock.feature.detail.VehicleDetailRoute
import com.jmmunoz.theblock.feature.inventory.InventoryRoute
import kotlinx.serialization.Serializable

@Serializable
data object InventoryDestination

@Serializable
data class VehicleDetailDestination(val vehicleId: String)

@Composable
fun TheBlockNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = InventoryDestination,
        modifier = modifier,
    ) {
        composable<InventoryDestination> {
            InventoryRoute(
                onVehicleClick = { vehicleId ->
                    navController.navigate(VehicleDetailDestination(vehicleId))
                },
            )
        }
        composable<VehicleDetailDestination> {
            VehicleDetailRoute(onBack = { navController.popBackStack() })
        }
    }
}
