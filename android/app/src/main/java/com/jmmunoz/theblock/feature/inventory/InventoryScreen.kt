package com.jmmunoz.theblock.feature.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.inventory.components.InventoryEmpty
import com.jmmunoz.theblock.feature.inventory.components.InventoryError
import com.jmmunoz.theblock.feature.inventory.components.InventoryLoading
import com.jmmunoz.theblock.feature.inventory.components.VehicleCard
import com.jmmunoz.theblock.feature.inventory.components.previewCard
import java.time.Duration

@Composable
fun InventoryRoute(
    onVehicleClick: (vehicleId: String) -> Unit,
    viewModel: InventoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    InventoryScreen(state = state, onAction = viewModel::onAction, onVehicleClick = onVehicleClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    state: InventoryUiState,
    onAction: (InventoryAction) -> Unit,
    onVehicleClick: (vehicleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.inventory_title)) }) },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when (state) {
            InventoryUiState.Loading -> InventoryLoading(contentModifier)
            InventoryUiState.Error -> InventoryError(onRetry = { onAction(InventoryAction.Retry) }, modifier = contentModifier)
            is InventoryUiState.Content ->
                if (state.cards.isEmpty()) {
                    InventoryEmpty(contentModifier)
                } else {
                    VehicleList(cards = state.cards, onVehicleClick = onVehicleClick, modifier = contentModifier)
                }
        }
    }
}

@Composable
private fun VehicleList(
    cards: List<VehicleCardUiModel>,
    onVehicleClick: (vehicleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items = cards, key = { it.id }, contentType = { "vehicle" }) { card ->
            VehicleCard(card = card, onClick = { onVehicleClick(card.id) })
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun InventoryContentPreview() {
    PreviewTheme {
        InventoryScreen(
            state = InventoryUiState.Content(
                listOf(
                    previewCard(id = "1", endsIn = Duration.ofMinutes(8)),
                    previewCard(id = "2", currentBid = null, bidCount = 0, titleStatus = TitleStatus.Rebuilt),
                    previewCard(id = "3", reserveStatus = ReserveStatus.Met, endsIn = Duration.ofDays(3)),
                    previewCard(id = "4", isExpired = true),
                ),
            ),
            onAction = {},
            onVehicleClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun InventoryLoadingPreview() {
    PreviewTheme { InventoryScreen(state = InventoryUiState.Loading, onAction = {}, onVehicleClick = {}) }
}

@Preview(showBackground = true)
@Composable
private fun InventoryErrorPreview() {
    PreviewTheme { InventoryScreen(state = InventoryUiState.Error, onAction = {}, onVehicleClick = {}) }
}
