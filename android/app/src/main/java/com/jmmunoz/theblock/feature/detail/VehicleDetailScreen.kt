package com.jmmunoz.theblock.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.formatCad
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.core.ui.isCompactHeight
import com.jmmunoz.theblock.domain.model.AuctionOutcome
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.bidding.BidSheet
import com.jmmunoz.theblock.feature.bidding.BuyNowDialog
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
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                val message = when (event) {
                    is VehicleDetailEvent.BidPlaced -> resources.getString(R.string.bid_placed, formatCad(event.amount))
                    VehicleDetailEvent.PurchaseNotAvailable -> resources.getString(R.string.purchase_not_available)
                    VehicleDetailEvent.PurchaseNetworkError -> resources.getString(R.string.purchase_network_error)
                }
                snackbarHostState.showSnackbar(message)
            }
        }
    }
    VehicleDetailScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        snackbarHostState = snackbarHostState,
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
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val compactHeight = isCompactHeight()
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
            // In landscape the panel moves into the details column instead (D27).
            if (state is VehicleDetailUiState.Content && !compactHeight) DetailAuctionPanel(state, onAction)
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            // Already applied above, so the panel's own navigation-bar padding doesn't add it twice in landscape.
            .consumeWindowInsets(innerPadding)
        when (state) {
            VehicleDetailUiState.Loading -> DetailLoading(contentModifier)
            VehicleDetailUiState.Error -> DetailError(onRetry = { onAction(VehicleDetailAction.Retry) }, modifier = contentModifier)
            VehicleDetailUiState.NotFound -> DetailNotFound(onBack = onBack, modifier = contentModifier)
            // Keyed on the vehicle, so showing another one starts at its first photo and the top of the page.
            is VehicleDetailUiState.Content -> key(state.vehicle.id) {
                DetailContent(
                    vehicle = state.vehicle,
                    sideBySide = compactHeight,
                    auctionPanel = { DetailAuctionPanel(state, onAction) },
                    modifier = contentModifier,
                )
            }
        }
    }
    if (state is VehicleDetailUiState.Content) {
        BiddingOverlays(state, onAction)
    }
}

/** The bid sheet and the Buy Now confirmation, shown from state so they survive rotation. */
@Composable
private fun BiddingOverlays(state: VehicleDetailUiState.Content, onAction: (VehicleDetailAction) -> Unit) {
    state.bidSheet?.let { sheet ->
        BidSheet(
            state = sheet,
            onAmountChange = { onAction(VehicleDetailAction.BidAmountChanged(it)) },
            onQuickAmount = { onAction(VehicleDetailAction.QuickAmountSelected(it)) },
            onSubmit = { onAction(VehicleDetailAction.SubmitBid) },
            onDismiss = { onAction(VehicleDetailAction.DismissBidSheet) },
        )
    }
    state.buyNowDialog?.let { dialog ->
        BuyNowDialog(
            state = dialog,
            onConfirm = { onAction(VehicleDetailAction.ConfirmBuyNow) },
            onDismiss = { onAction(VehicleDetailAction.DismissBuyNow) },
        )
    }
}

@Composable
private fun DetailAuctionPanel(state: VehicleDetailUiState.Content, onAction: (VehicleDetailAction) -> Unit) {
    AuctionPanel(
        auction = state.auction,
        onBidClick = { onAction(VehicleDetailAction.OpenBidSheet) },
        onBuyNowClick = { onAction(VehicleDetailAction.OpenBuyNow) },
    )
}

/**
 * Portrait: photos on top, then the details, all scrolling. Landscape ([sideBySide]): a 4:3 band
 * would be taller than the screen, so the photos take the left half at full height and the details
 * scroll on the right above the [auctionPanel] (D27).
 */
@Composable
private fun DetailContent(
    vehicle: VehicleDetailUiModel,
    sideBySide: Boolean,
    auctionPanel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Created above the layout switch, so rotating keeps the current photo and scroll position.
    val pagerState = rememberPagerState(pageCount = { vehicle.imageUrls.size })
    val scrollState = rememberScrollState()
    if (sideBySide) {
        Row(modifier = modifier) {
            PhotoGallery(
                imageUrls = vehicle.imageUrls,
                title = vehicle.title,
                pagerState = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                DetailSections(
                    vehicle = vehicle,
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                )
                auctionPanel()
            }
        }
    } else {
        Column(modifier = modifier.verticalScroll(scrollState)) {
            PhotoGallery(
                imageUrls = vehicle.imageUrls,
                title = vehicle.title,
                pagerState = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f),
            )
            DetailSections(vehicle)
        }
    }
}

@Composable
private fun DetailSections(vehicle: VehicleDetailUiModel, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        DetailHeader(vehicle)
        SpecsSection(vehicle)
        ConditionSection(vehicle)
        DamageSection(vehicle.damageNotes)
        DealershipSection(vehicle)
    }
}

@Composable
private fun DetailPreview(state: VehicleDetailUiState) {
    PreviewTheme {
        VehicleDetailScreen(state = state, onAction = {}, onBack = {})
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

