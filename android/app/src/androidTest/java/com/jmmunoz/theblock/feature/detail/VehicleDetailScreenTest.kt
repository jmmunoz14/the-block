package com.jmmunoz.theblock.feature.detail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.platform.app.InstrumentationRegistry
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.core.theme.TheBlockTheme
import com.jmmunoz.theblock.core.ui.LocalClock
import com.jmmunoz.theblock.core.ui.PreviewNow
import com.jmmunoz.theblock.domain.model.AuctionOutcome
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.feature.bidding.BuyNowDialogUiState
import com.jmmunoz.theblock.feature.bidding.previewBidSheet
import com.jmmunoz.theblock.feature.detail.components.previewPanel
import com.jmmunoz.theblock.feature.detail.components.previewVehicle
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VehicleDetailScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun setContent(
        state: VehicleDetailUiState,
        onAction: (VehicleDetailAction) -> Unit = {},
        onBack: (() -> Unit)? = {},
    ) {
        // The preview fixtures' end times are relative to PreviewNow, so a frozen clock there gives fixed countdowns.
        composeRule.setContent {
            CompositionLocalProvider(LocalClock provides Clock { PreviewNow }) {
                TheBlockTheme {
                    VehicleDetailScreen(state = state, onAction = onAction, onBack = onBack)
                }
            }
        }
    }

    private fun content(
        auction: AuctionPanelUiModel = previewPanel(),
        vehicle: VehicleDetailUiModel = previewVehicle(),
    ) = VehicleDetailUiState.Content(vehicle, auction)

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    @Test
    fun openLotShowsPriceBidsCountdownAndEnabledActions() {
        setContent(content(previewPanel(endsIn = Duration.ofMinutes(10))))

        composeRule.onNodeWithText("$21,000").assertIsDisplayed()
        composeRule.onNodeWithText("11 bids").assertIsDisplayed()
        composeRule.onNodeWithText("10:00").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.reserve_not_met)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.place_bid)).assertIsEnabled()
        composeRule.onNodeWithText(text(R.string.buy_now_for, "$30,000")).assertIsEnabled()
    }

    @Test
    fun buyNowIsHiddenWithoutABuyNowPrice() {
        setContent(content(previewPanel(buyNowPrice = null)))

        composeRule.onNodeWithText(text(R.string.place_bid)).assertIsEnabled()
        composeRule.onNodeWithText(text(R.string.buy_now_for, "$30,000")).assertDoesNotExist()
    }

    @Test
    fun expiredLotShowsOutcomeAndDisablesBidding() {
        setContent(content(previewPanel(outcome = AuctionOutcome.ReserveNotMet)))

        composeRule.onNodeWithText(text(R.string.status_expired)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.outcome_reserve_not_met, "$21,000")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.place_bid)).assertIsNotEnabled()
        composeRule.onNodeWithText(text(R.string.buy_now_for, "$30,000")).assertDoesNotExist()
    }

    @Test
    fun expiredWinningLotSaysWinningBidAndNeverSold() {
        setContent(content(previewPanel(reserveStatus = ReserveStatus.Met, outcome = AuctionOutcome.WonByHighestBid)))

        composeRule.onNodeWithText(text(R.string.outcome_won, "$21,000")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.reserve_met)).assertIsDisplayed()
        composeRule.onAllNodesWithText("Sold", substring = true).assertCountEquals(0)
    }

    @Test
    fun expiredLotWithNoBidsSaysSo() {
        setContent(content(previewPanel(currentBid = null, bidCount = 0, outcome = AuctionOutcome.NoBids)))

        composeRule.onNodeWithText(text(R.string.outcome_no_bids)).assertIsDisplayed()
    }

    @Test
    fun boughtLotShowsConfirmationAndNoBidButton() {
        setContent(content(previewPanel(outcome = AuctionOutcome.BoughtWithBuyNow)))

        composeRule.onNodeWithText(text(R.string.outcome_bought)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.outcome_bought_price, "$30,000")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.place_bid)).assertDoesNotExist()
    }

    @Test
    fun swipingTheGalleryMovesTheIndicator() {
        val vehicle = previewVehicle().copy(imageUrls = List(3) { "photo-$it" })
        setContent(content(vehicle = vehicle))

        composeRule.onNodeWithText("1 / 3").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.detail_photo_description, 1, 3, vehicle.title))
            .performTouchInput { swipeLeft() }

        composeRule.onNodeWithText("2 / 3").assertIsDisplayed()
    }

    @Test
    fun emptyDamageNotesShowNoReportedDamage() {
        setContent(content(vehicle = previewVehicle(damageNotes = emptyList())))

        composeRule.onNodeWithText(text(R.string.damage_none)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun conditionGradeIsReadAsAGradeNotAsProgress() {
        setContent(content())

        composeRule.onNodeWithContentDescription(text(R.string.condition_grade_description, "4.2"))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(0)
    }

    @Test
    fun errorStateRetrySendsRetryAction() {
        val actions = mutableListOf<VehicleDetailAction>()
        setContent(VehicleDetailUiState.Error, onAction = { actions += it })

        composeRule.onNodeWithText(text(R.string.retry)).performClick()

        assertEquals(listOf(VehicleDetailAction.Retry), actions)
    }

    @Test
    fun notFoundOffersBack() {
        var backClicks = 0
        setContent(VehicleDetailUiState.NotFound, onBack = { backClicks++ })

        composeRule.onNodeWithText(text(R.string.detail_not_found)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.navigate_back)).performClick()

        assertEquals(1, backClicks)
    }

    @Test
    fun panelButtonsOpenTheBidSheetAndTheBuyNowConfirmation() {
        val actions = mutableListOf<VehicleDetailAction>()
        setContent(content(), onAction = { actions += it })

        composeRule.onNodeWithText(text(R.string.place_bid)).performClick()
        composeRule.onNodeWithText(text(R.string.buy_now_for, "$30,000")).performClick()

        assertEquals(listOf(VehicleDetailAction.OpenBidSheet, VehicleDetailAction.OpenBuyNow), actions)
    }

    @Test
    fun bidSheetIsShownFromState() {
        setContent(content().copy(bidSheet = previewBidSheet()))

        composeRule.onNodeWithText(text(R.string.bid_sheet_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.bid_place_amount, "$21,500")).assertIsEnabled()
    }

    @Test
    fun buyNowConfirmationIsShownFromStateAndConfirmSendsTheAction() {
        val actions = mutableListOf<VehicleDetailAction>()
        val dialog = BuyNowDialogUiState(price = 30_000, fromBidSheet = false, isPurchasing = false)
        setContent(content().copy(buyNowDialog = dialog), onAction = { actions += it })

        composeRule.onNodeWithText(text(R.string.buy_now_dialog_title, "$30,000")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.buy_now_confirm)).performClick()

        assertEquals(listOf(VehicleDetailAction.ConfirmBuyNow), actions)
    }
}
