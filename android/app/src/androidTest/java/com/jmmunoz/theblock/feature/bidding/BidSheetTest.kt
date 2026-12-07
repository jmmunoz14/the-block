package com.jmmunoz.theblock.feature.bidding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.domain.bidding.BidValidation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BidSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    private fun setContent(
        state: BidSheetUiState,
        onQuickAmount: (Long) -> Unit = {},
        onSubmit: () -> Unit = {},
    ) {
        composeRule.setContent {
            PreviewTheme {
                BidSheetContent(state, onAmountChange = {}, onQuickAmount = onQuickAmount, onSubmit = onSubmit)
            }
        }
    }

    private fun submitButton() = composeRule.onNode(hasClickAction() and hasText(text(R.string.bid_place_amount, "$21,500")))

    @Test
    fun showsThePrefilledMinimumAndQuickAmountsAsTotals() {
        val selected = mutableListOf<Long>()
        setContent(previewBidSheet(), onQuickAmount = { selected += it })

        composeRule.onNodeWithText(text(R.string.bid_minimum_hint, "$21,500")).assertIsDisplayed()
        composeRule.onNodeWithText("21500").assertIsDisplayed()
        composeRule.onNodeWithText("$24,000").performClick()
        submitButton().assertIsEnabled()

        assertEquals(listOf(24_000L), selected)
    }

    @Test
    fun anAmountBelowTheMinimumShowsAnErrorAndDisablesSubmit() {
        setContent(previewBidSheet(amountText = "20000", validation = BidValidation.TooLow(21_500)))

        composeRule.onNodeWithText(text(R.string.bid_error_too_low, "$21,500")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.bid_place_amount, "$20,000")).assertIsNotEnabled()
    }

    @Test
    fun anAmountOffTheIncrementShowsAnErrorAndDisablesSubmit() {
        setContent(previewBidSheet(amountText = "21750", validation = BidValidation.InvalidIncrement))

        composeRule.onNodeWithText(text(R.string.bid_error_increment)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.bid_place_amount, "$21,750")).assertIsNotEnabled()
    }

    @Test
    fun anAmountThatIsNotWholeDollarsShowsAnErrorAndNoAmountOnTheButton() {
        setContent(previewBidSheet(amountText = "21500.00", validation = null, isInvalidAmount = true))

        composeRule.onNodeWithText("21500.00").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.amount_error_whole_dollars)).assertIsDisplayed()
        // The button never shows a transformed amount such as $2,150,000.
        composeRule.onNode(hasClickAction() and hasText(text(R.string.place_bid))).assertIsNotEnabled()
    }

    @Test
    fun anEndedAuctionIsReportedEvenWithAnEmptyAmount() {
        setContent(previewBidSheet(amountText = "", validation = null, quickAmounts = emptyList(), isAuctionEnded = true))

        composeRule.onNodeWithText(text(R.string.bid_error_ended)).assertIsDisplayed()
        composeRule.onNode(hasClickAction() and hasText(text(R.string.place_bid))).assertIsNotEnabled()
    }

    @Test
    fun whileSubmittingTheButtonShowsProgressAndCantBeTapped() {
        var submits = 0
        setContent(previewBidSheet(isSubmitting = true), onSubmit = { submits++ })

        val button = composeRule.onNode(hasClickAction() and hasAnyDescendant(hasContentDescription(text(R.string.bid_submitting))))
        button.assertIsDisplayed().assertIsNotEnabled()
        button.performClick()

        assertEquals(0, submits)
    }

    @Test
    fun anEndedAuctionDisablesSubmit() {
        setContent(previewBidSheet(validation = BidValidation.AuctionEnded, quickAmounts = emptyList()))

        composeRule.onNodeWithText(text(R.string.bid_error_ended)).assertIsDisplayed()
        submitButton().assertIsNotEnabled()
    }

    @Test
    fun anAmountReachingBuyNowOffersThePurchase() {
        var submits = 0
        setContent(
            previewBidSheet(amountText = "31000", validation = BidValidation.MeetsBuyNow(30_000)),
            onSubmit = { submits++ },
        )

        composeRule.onNodeWithText(text(R.string.bid_meets_buy_now, "$30,000")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.buy_now_for, "$30,000")).assertIsEnabled().performClick()

        assertEquals(1, submits)
    }

    @Test
    fun whenTheMinimumEqualsBuyNowThereAreNoQuickAmounts() {
        setContent(
            previewBidSheet(
                amountText = "32500",
                minimumBid = 32_500,
                validation = BidValidation.MeetsBuyNow(32_500),
                quickAmounts = emptyList(),
            ),
        )

        composeRule.onNodeWithText("$32,500").assertDoesNotExist() // no chip; the hint and button use other text
        composeRule.onNodeWithText(text(R.string.buy_now_for, "$32,500")).assertIsEnabled()
    }

    @Test
    fun aNetworkFailureShowsAnInlineError() {
        setContent(previewBidSheet(submitError = BidSubmitError.Network))

        composeRule.onNodeWithText(text(R.string.bid_error_network)).assertIsDisplayed()
        submitButton().assertIsEnabled()
    }
}
