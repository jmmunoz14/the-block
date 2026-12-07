package com.jmmunoz.theblock.feature.inventory

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.core.ui.isCompactHeight
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.inventory.components.InventoryEmpty
import com.jmmunoz.theblock.feature.inventory.components.InventoryError
import com.jmmunoz.theblock.feature.inventory.components.InventoryFilterBar
import com.jmmunoz.theblock.feature.inventory.components.InventoryLoading
import com.jmmunoz.theblock.feature.inventory.components.InventoryNoMatches
import com.jmmunoz.theblock.feature.inventory.components.VehicleCard
import com.jmmunoz.theblock.feature.inventory.components.previewCard
import java.time.Duration
import kotlinx.coroutines.launch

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
    val compactHeight = isCompactHeight()
    // In landscape the app bar hides while the list scrolls down, so the cards get the height (D27).
    // Portrait keeps a fixed bar: there's room for it.
    val enterAlways = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val scrollBehavior = enterAlways.takeIf { compactHeight }
    Scaffold(
        modifier = if (scrollBehavior != null) modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else modifier,
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.inventory_title)) }, scrollBehavior = scrollBehavior)
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when (state) {
            InventoryUiState.Loading -> InventoryLoading(contentModifier)
            InventoryUiState.Error -> InventoryError(onRetry = { onAction(InventoryAction.Retry) }, modifier = contentModifier)
            is InventoryUiState.Content -> InventoryContent(
                state = state,
                onAction = onAction,
                onVehicleClick = onVehicleClick,
                compactHeight = compactHeight,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun InventoryContent(
    state: InventoryUiState.Content,
    onAction: (InventoryAction) -> Unit,
    onVehicleClick: (vehicleId: String) -> Unit,
    compactHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }
    ScrollToTopOnFilterChange(filters = state.filters, listState = listState)

    // The bar sits above the list, not inside it, so it stays pinned while the cards scroll.
    Column(modifier = modifier) {
        InventoryFilterBar(
            searchText = state.searchText,
            filters = state.filters,
            options = state.options,
            onAction = onAction,
            singleRow = compactHeight,
        )
        // Read in the draw phase, so scrolling never recomposes the screen.
        HorizontalDivider(Modifier.graphicsLayer { alpha = if (isScrolled) 1f else 0f })
        val bodyModifier = Modifier
            .fillMaxWidth()
            .weight(1f)
        when {
            state.cards.isNotEmpty() ->
                VehicleList(cards = state.cards, listState = listState, onVehicleClick = onVehicleClick, modifier = bodyModifier)
            state.totalListed == 0 -> InventoryEmpty(bodyModifier)
            else -> InventoryNoMatches(onClearFilters = { onAction(InventoryAction.ClearFilters) }, modifier = bodyModifier)
        }
    }
}

/**
 * New filters mean a new list, so start it from the top. The last filters seen are saved, so a
 * rotation (same filters) keeps the scroll position. [filters] arrives together with the cards it
 * produced, so the jump happens after the new list is in place.
 */
@Composable
private fun ScrollToTopOnFilterChange(filters: InventoryFilters, listState: LazyListState) {
    var lastFilters by rememberSaveable { mutableStateOf(filters) }
    LaunchedEffect(filters) {
        if (filters != lastFilters) {
            lastFilters = filters
            listState.scrollToItem(0)
        }
    }
}

@Composable
private fun VehicleList(
    cards: List<VehicleCardUiModel>,
    listState: LazyListState,
    onVehicleClick: (vehicleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showScrollToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > SCROLL_TO_TOP_THRESHOLD } }
    val scope = rememberCoroutineScope()
    Box(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            // Room under the last card for the FAB. Kept even while it's hidden, so the content never jumps.
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + FabSize + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = cards, key = { it.id }, contentType = { "vehicle" }) { card ->
                // Lots that expire drop to the bottom, and price sorts reorder after a bid: animate those moves.
                VehicleCard(card = card, onClick = { onVehicleClick(card.id) }, modifier = Modifier.animateItem())
            }
        }
        AnimatedVisibility(
            visible = showScrollToTop,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            FloatingActionButton(onClick = { scope.launch { listState.animateScrollToItem(0) } }) {
                Icon(painterResource(R.drawable.ic_arrow_upward), contentDescription = stringResource(R.string.scroll_to_top))
            }
        }
    }
}

private const val SCROLL_TO_TOP_THRESHOLD = 5
private val FabSize = 56.dp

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
private fun InventoryNoMatchesPreview() {
    PreviewTheme {
        InventoryScreen(
            state = InventoryUiState.Content(
                cards = emptyList(),
                filters = InventoryFilters(query = "lamborghini"),
                totalListed = 200,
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
