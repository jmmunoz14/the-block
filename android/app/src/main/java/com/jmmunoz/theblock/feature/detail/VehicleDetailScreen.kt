package com.jmmunoz.theblock.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.domain.model.AuctionOutcome
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.detail.components.AuctionPanel
import com.jmmunoz.theblock.feature.detail.components.ConditionSection
import com.jmmunoz.theblock.feature.detail.components.DamageSection
import com.jmmunoz.theblock.feature.detail.components.DealershipSection
import com.jmmunoz.theblock.feature.detail.components.DetailError
import com.jmmunoz.theblock.feature.detail.components.DetailHeader
import com.jmmunoz.theblock.feature.detail.components.DetailLoading
import com.jmmunoz.theblock.feature.detail.components.DetailNotFound
import com.jmmunoz.theblock.feature.detail.components.PhotoGallery
import com.jmmunoz.theblock.feature.detail.components.SpecsSection
import com.jmmunoz.theblock.feature.detail.components.previewPanel
import com.jmmunoz.theblock.feature.detail.components.previewVehicle

@Composable
fun VehicleDetailRoute(
    onBack: () -> Unit,
    viewModel: VehicleDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    VehicleDetailScreen(
        state = state,
        onAction = viewModel::onAction,
        // The bidding flow is slice 5; the buttons already follow their final enabled/visible rules.
        onBidClick = {},
        onBuyNowClick = {},
        onBack = onBack,
    )
}

/**
 * Stateless, with no navigation or Hilt inside, so it can sit in a detail pane later. A null
 * [onBack] hides the back arrow (the list is still on screen in a two-pane layout).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleDetailScreen(
    state: VehicleDetailUiState,
    onAction: (VehicleDetailAction) -> Unit,
    onBidClick: () -> Unit,
    onBuyNowClick: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.vehicle_detail_title)) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.navigate_back),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (state is VehicleDetailUiState.Content) {
                AuctionPanel(auction = state.auction, onBidClick = onBidClick, onBuyNowClick = onBuyNowClick)
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when (state) {
            VehicleDetailUiState.Loading -> DetailLoading(contentModifier)
            VehicleDetailUiState.Error -> DetailError(onRetry = { onAction(VehicleDetailAction.Retry) }, modifier = contentModifier)
            VehicleDetailUiState.NotFound -> DetailNotFound(onBack = onBack, modifier = contentModifier)
            // Keyed on the vehicle, so showing another one starts at its first photo and the top of the page.
            is VehicleDetailUiState.Content -> key(state.vehicle.id) {
                DetailContent(vehicle = state.vehicle, modifier = contentModifier)
            }
        }
    }
}

@Composable
private fun DetailContent(vehicle: VehicleDetailUiModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        PhotoGallery(imageUrls = vehicle.imageUrls, title = vehicle.title)
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            DetailHeader(vehicle)
            SpecsSection(vehicle)
            ConditionSection(vehicle)
            DamageSection(vehicle.damageNotes)
            DealershipSection(vehicle)
        }
    }
}

@Composable
private fun DetailPreview(state: VehicleDetailUiState) {
    PreviewTheme {
        VehicleDetailScreen(state = state, onAction = {}, onBidClick = {}, onBuyNowClick = {}, onBack = {})
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun VehicleDetailOpenPreview() {
    DetailPreview(VehicleDetailUiState.Content(previewVehicle(), previewPanel()))
}

@Preview(showBackground = true)
@Composable
private fun VehicleDetailExpiredPreview() {
    DetailPreview(
        VehicleDetailUiState.Content(
            previewVehicle(titleStatus = TitleStatus.Rebuilt, damageNotes = listOf("Scratch on rear bumper")),
            previewPanel(outcome = AuctionOutcome.ReserveNotMet),
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun VehicleDetailBoughtPreview() {
    DetailPreview(VehicleDetailUiState.Content(previewVehicle(), previewPanel(outcome = AuctionOutcome.BoughtWithBuyNow)))
}

@Preview(showBackground = true)
@Composable
private fun VehicleDetailNotFoundPreview() {
    DetailPreview(VehicleDetailUiState.NotFound)
}

@Preview(showBackground = true)
@Composable
private fun VehicleDetailLoadingPreview() {
    DetailPreview(VehicleDetailUiState.Loading)
}
