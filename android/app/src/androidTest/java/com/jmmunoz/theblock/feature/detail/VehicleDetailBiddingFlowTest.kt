package com.jmmunoz.theblock.feature.detail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.core.theme.TheBlockTheme
import com.jmmunoz.theblock.core.ui.LocalClock
import com.jmmunoz.theblock.data.remote.FakeAuctionApi
import com.jmmunoz.theblock.data.repository.DefaultAuctionRepository
import com.jmmunoz.theblock.domain.bidding.BidValidator
import java.time.Instant
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test

/**
 * The bid flow end to end on the real ViewModel, repository and fake server (no latency): the panel price
 * updates after a bid (SPEC §5), and a failed purchase from the sheet surfaces its error. Expiry is covered by
 * the ViewModel tests on virtual time instead; here the purchase fails through the fake server's failure rate.
 */
class VehicleDetailBiddingFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // Frozen, so every lot stays open for the whole test and the countdown text is stable.
    private val clock = Clock { Instant.parse("2026-12-06T12:00:00Z") }
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun tearDown() = repositoryScope.cancel()

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    private val validator = BidValidator(clock)
    private val api = FakeAuctionApi(
        readSeedJson = { context.assets.open("vehicles.json").bufferedReader().use { it.readText() } },
        clock = clock,
        validator = validator,
        defaultDispatcher = Dispatchers.Default,
        latency = Duration.ZERO,
    )

    private fun showDetail(vehicleId: String) {
        val repository = DefaultAuctionRepository(api, clock, Dispatchers.Default, repositoryScope)
        val viewModel = VehicleDetailViewModel(vehicleId, repository, validator)
        composeRule.setContent {
            CompositionLocalProvider(LocalClock provides clock) {
                TheBlockTheme { VehicleDetailRoute(onBack = {}, viewModel = viewModel) }
            }
        }
    }

    @Test
    fun placingABidUpdatesThePanelAndConfirms() {
        // A-0004 in the dataset: current bid $34,000, Buy Now $51,500.
        showDetail("1dfa77c7-854a-4ada-bf95-6220eeb28d01")

        composeRule.waitUntil(TIMEOUT_MS) { composeRule.onAllNodes(hasText("$34,000")).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText(text(R.string.place_bid)).performClick()
        composeRule.onNodeWithText(text(R.string.bid_place_amount, "$34,500")).performClick()

        // The bid count only changes in the panel, and the sheet's "$34,500" chip must be gone before checking the price.
        composeRule.waitUntil(TIMEOUT_MS) { composeRule.onAllNodes(hasText("10 bids")).fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasText(text(R.string.bid_sheet_title))).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("$34,500").assertIsDisplayed()
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasText(text(R.string.bid_placed, "$34,500"))).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun aFailedBuyNowFromTheBidSheetClosesTheSheetSoTheErrorIsVisible() {
        // D-0042 in the dataset: the minimum next bid already equals Buy Now ($33,000).
        showDetail("ddf89062-1b82-4428-8c18-f7406b0300be")

        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasText(text(R.string.place_bid))).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(text(R.string.place_bid)).performClick()
        // The sheet's pre-filled amount is the purchase, so its button opens the confirmation.
        // The panel has a "Buy now $33,000" button too: pick the sheet's, next to the sheet's minimum-bid hint.
        composeRule.onNode(
            hasText(text(R.string.buy_now_for, "$33,000")) and hasAnySibling(hasText(text(R.string.bid_minimum_hint, "$33,000"))),
        ).performClick()
        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasText(text(R.string.buy_now_confirm))).fetchSemanticsNodes().isNotEmpty()
        }

        api.failureRate = 1.0
        composeRule.onNodeWithText(text(R.string.buy_now_confirm)).performClick()

        composeRule.waitUntil(TIMEOUT_MS) {
            composeRule.onAllNodes(hasText(text(R.string.purchase_network_error))).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(text(R.string.purchase_network_error)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.bid_sheet_title)).assertDoesNotExist()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
