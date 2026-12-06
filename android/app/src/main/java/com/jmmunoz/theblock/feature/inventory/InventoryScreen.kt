package com.jmmunoz.theblock.feature.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.theme.TheBlockTheme

// Placeholder until slice 2 brings the real list; it only proves navigation to the detail screen.
private const val SAMPLE_VEHICLE_ID = "sample-vehicle"

@Composable
fun InventoryRoute(onVehicleClick: (vehicleId: String) -> Unit) {
    InventoryScreen(onVehicleClick = onVehicleClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    onVehicleClick: (vehicleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.inventory_title)) }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.inventory_placeholder),
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = { onVehicleClick(SAMPLE_VEHICLE_ID) },
                modifier = Modifier.padding(top = 16.dp),
            ) {
                Text(stringResource(R.string.inventory_open_sample))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun InventoryScreenPreview() {
    TheBlockTheme {
        InventoryScreen(onVehicleClick = {})
    }
}
