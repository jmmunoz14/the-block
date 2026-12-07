package com.jmmunoz.theblock.feature.inventory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.core.theme.TheBlockTheme
import com.jmmunoz.theblock.core.ui.AuctionCountdown
import com.jmmunoz.theblock.core.ui.LocalClock
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.inventory.components.PriceRangeContent
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class InventoryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val origin = Instant.parse("2026-12-06T12:00:00Z")
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** "Now" follows the compose test clock, so advancing it moves `delay()` and the clock together. */
    private fun setContent(content: @Composable () -> Unit) {
        val start = composeRule.mainClock.currentTime
        val clock = Clock { origin.plusMillis(composeRule.mainClock.currentTime - start) }
        composeRule.setContent {
            CompositionLocalProvider(LocalClock provides clock) {
                TheBlockTheme(content = content)
            }
        }
    }

    private fun card(id: String, endsIn: Duration, isExpired: Boolean = false) = VehicleCardUiModel(
        id = id,
        title = "2021 Toyota RAV4 XLE $id",
        imageUrl = null,
        odometerKm = 48_210,
        location = "Mississauga, Ontario",
        currentBid = 21_000,
        startingBid = 15_000,
        bidCount = 11,
        endsAt = origin + endsIn,
        isExpired = isExpired,
        reserveStatus = ReserveStatus.NotMet,
        titleStatus = TitleStatus.Clean,
    )

    @Test
    fun loadingStateShowsProgress() {
        setContent { InventoryScreen(InventoryUiState.Loading, onAction = {}, onVehicleClick = {}) }

        composeRule.onNodeWithContentDescription(context.getString(R.string.inventory_loading)).assertIsDisplayed()
    }

    @Test
    fun errorStateRetrySendsRetryAction() {
        val actions = mutableListOf<InventoryAction>()
        setContent { InventoryScreen(InventoryUiState.Error, onAction = { actions += it }, onVehicleClick = {}) }

        composeRule.onNodeWithText(context.getString(R.string.inventory_error)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.retry)).performClick()

        assertEquals(listOf(InventoryAction.Retry), actions)
    }

    @Test
    fun expiredCardShowsExpiredBadgeInsteadOfCountdown() {
        setContent {
            InventoryScreen(
                InventoryUiState.Content(listOf(card("x", Duration.ofMinutes(-5), isExpired = true))),
                onAction = {},
                onVehicleClick = {},
            )
        }

        composeRule.onNodeWithText(context.getString(R.string.status_expired)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.vehicle_time_left)).assertDoesNotExist()
    }

    @Test
    fun clickingCardOpensThatVehicle() {
        val clicked = mutableListOf<String>()
        setContent {
            InventoryScreen(
                InventoryUiState.Content(listOf(card("x", Duration.ofHours(3)))),
                onAction = {},
                onVehicleClick = { clicked += it },
            )
        }

        composeRule.onNodeWithText("2021 Toyota RAV4 XLE x").performClick()

        assertEquals(listOf("x"), clicked)
    }

    private fun content(
        cards: List<VehicleCardUiModel> = listOf(card("x", Duration.ofHours(3))),
        filters: InventoryFilters = InventoryFilters(),
        totalListed: Int = cards.size,
    ) = InventoryUiState.Content(
        cards = cards,
        filters = filters,
        options = FilterOptions(makes = listOf("Honda", "Mazda"), models = listOf("CX-5"), bodyStyles = listOf("SUV")),
        totalListed = totalListed,
    )

    @Test
    fun typingInSearchSendsQueryChanged() {
        val actions = mutableListOf<InventoryAction>()
        setContent { InventoryScreen(content(), onAction = { actions += it }, onVehicleClick = {}) }

        composeRule.onNode(hasSetTextAction()).performTextInput("civic")

        assertEquals(listOf<InventoryAction>(InventoryAction.QueryChanged("civic")), actions)
    }

    @Test
    fun activeChipClearIconClearsThatFilterOnly() {
        val actions = mutableListOf<InventoryAction>()
        setContent {
            InventoryScreen(content(filters = InventoryFilters(make = "Mazda")), onAction = { actions += it }, onVehicleClick = {})
        }

        val make = context.getString(R.string.filter_make)
        composeRule.onNodeWithContentDescription(context.getString(R.string.filter_clear, make)).performClick()

        assertEquals(listOf<InventoryAction>(InventoryAction.MakeSelected(null)), actions)
    }

    @Test
    fun activeChipClearTargetIsAtLeast48dp() {
        setContent {
            InventoryScreen(content(filters = InventoryFilters(make = "Mazda")), onAction = {}, onVehicleClick = {})
        }

        val make = context.getString(R.string.filter_make)
        composeRule.onNodeWithContentDescription(context.getString(R.string.filter_clear, make))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun noMatchesOffersClearFilters() {
        val actions = mutableListOf<InventoryAction>()
        setContent {
            InventoryScreen(
                content(cards = emptyList(), filters = InventoryFilters(query = "lamborghini"), totalListed = 3),
                onAction = { actions += it },
                onVehicleClick = {},
            )
        }

        composeRule.onNodeWithText(context.getString(R.string.inventory_no_matches)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.clear_filters)).performClick()

        assertEquals(listOf<InventoryAction>(InventoryAction.ClearFilters), actions)
    }

    @Test
    fun priceSheetFlagsADecimalBudgetInsteadOfRewritingIt() {
        val applied = mutableListOf<Pair<Long?, Long?>>()
        setContent { PriceRangeContent(initialMin = null, initialMax = null, onApply = { min, max -> applied += min to max }) }

        composeRule.onNodeWithText(context.getString(R.string.price_max)).performTextInput("21500.00")

        composeRule.onNodeWithText("21500.00").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.amount_error_whole_dollars)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.price_apply)).assertIsNotEnabled()
    }

    @Test
    fun priceSheetBlocksApplyWhileMinimumExceedsMaximum() {
        val applied = mutableListOf<Pair<Long?, Long?>>()
        setContent { PriceRangeContent(initialMin = null, initialMax = 20_000, onApply = { min, max -> applied += min to max }) }
        val apply = composeRule.onNodeWithText(context.getString(R.string.price_apply))
        val error = context.getString(R.string.price_min_above_max)

        composeRule.onNodeWithText(context.getString(R.string.price_min)).performTextInput("30000")
        composeRule.onNodeWithText(error).assertIsDisplayed()
        apply.assertIsNotEnabled()

        composeRule.onNodeWithText(context.getString(R.string.price_min)).performTextReplacement("15000")
        composeRule.onNodeWithText(error).assertDoesNotExist()
        apply.assertIsEnabled().performClick()

        assertEquals(listOf<Pair<Long?, Long?>>(15_000L to 20_000L), applied)
    }

    @Test
    fun searchBarStaysPinnedWhileTheListScrolls() {
        val cards = (1..30).map { card("v$it", Duration.ofHours(it.toLong())) }
        setContent { InventoryScreen(content(cards = cards), onAction = {}, onVehicleClick = {}) }

        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(cards.lastIndex)

        composeRule.onNodeWithText("2021 Toyota RAV4 XLE v30").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun scrollToTopButtonAppearsAfterScrollingAndReturnsToFirstCard() {
        val cards = (1..30).map { card("v$it", Duration.ofHours(it.toLong())) }
        setContent { InventoryScreen(content(cards = cards), onAction = {}, onVehicleClick = {}) }
        val scrollToTop = composeRule.onNodeWithContentDescription(context.getString(R.string.scroll_to_top))

        scrollToTop.assertDoesNotExist()

        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        scrollToTop.assertIsDisplayed().performClick()

        composeRule.onNodeWithText("2021 Toyota RAV4 XLE v1").assertIsDisplayed()
        scrollToTop.assertDoesNotExist()
    }

    @Test
    fun countdownTicksEverySecondUnderAnHour() {
        composeRule.mainClock.autoAdvance = false
        setContent { AuctionCountdown(endsAt = origin + Duration.ofSeconds(10)) }

        composeRule.onNodeWithText("00:10").assertIsDisplayed()
        // The effect starts a frame after composition, so its first tick lands just past 1 s.
        // Halfway through the next second is unambiguous: 8.5 s left rounds up to 00:09.
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.onNodeWithText("00:09").assertIsDisplayed()
    }
}
