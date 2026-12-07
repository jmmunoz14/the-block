package com.jmmunoz.theblock.feature.bidding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.PreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BuyNowDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    private fun setContent(state: BuyNowDialogUiState, onConfirm: () -> Unit = {}, onDismiss: () -> Unit = {}) {
        composeRule.setContent { PreviewTheme { BuyNowDialog(state, onConfirm = onConfirm, onDismiss = onDismiss) } }
    }

    @Test
    fun fromThePanelItShowsThePriceAndOffersCancel() {
        var dismissals = 0
        setContent(BuyNowDialogUiState(price = 30_000, fromBidSheet = false, isPurchasing = false), onDismiss = { dismissals++ })

        composeRule.onNodeWithText(text(R.string.buy_now_dialog_title, "$30,000")).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.buy_now_edit_bid)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.buy_now_cancel)).performClick()

        assertEquals(1, dismissals)
    }

    @Test
    fun fromABidItOffersEditBidNeverBidAnyway() {
        setContent(BuyNowDialogUiState(price = 30_000, fromBidSheet = true, isPurchasing = false))

        composeRule.onNodeWithText(text(R.string.buy_now_edit_bid)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.buy_now_cancel)).assertDoesNotExist()
    }

    @Test
    fun whilePurchasingBothButtonsAreDisabled() {
        setContent(BuyNowDialogUiState(price = 30_000, fromBidSheet = false, isPurchasing = true))

        composeRule.onNodeWithContentDescription(text(R.string.buy_now_purchasing)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.buy_now_cancel)).assertIsNotEnabled()
    }
}
