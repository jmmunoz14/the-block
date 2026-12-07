package com.jmmunoz.theblock.feature.detail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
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
 * updates after a bid (SPEC §5). Expiry is covered by the ViewModel tests on virtual time instead.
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

    @Test
    fun placingABidUpdatesThePanelAndConfirms() {
        val validator = BidValidator(clock)
        val api = FakeAuctionApi(
            readSeedJson = { context.assets.open("vehicles.json").bufferedReader().use { it.readText() } },
            clock = clock,
            validator = validator,
            defaultDispatcher = Dispatchers.Default,
            latency = Duration.ZERO,
        )
        val repository = DefaultAuctionRepository(api, clock, Dispatchers.Default, repositoryScope)
        // A-0004 in the dataset: current bid $34,000, Buy Now $51,500.
        val viewModel = VehicleDetailViewModel("1dfa77c7-854a-4ada-bf95-6220eeb28d01", repository, validator)

        composeRule.setContent {
            CompositionLocalProvider(LocalClock provides clock) {
                TheBlockTheme { VehicleDetailRoute(onBack = {}, viewModel = viewModel) }
            }
        }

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

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
