package com.jmmunoz.theblock.feature.detail

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.jmmunoz.theblock.data.remote.AuctionApi
import com.jmmunoz.theblock.data.remote.FakeAuctionApi
import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import com.jmmunoz.theblock.data.repository.BidResult
import com.jmmunoz.theblock.data.repository.DefaultAuctionRepository
import com.jmmunoz.theblock.data.repository.LotsState
import com.jmmunoz.theblock.data.repository.PurchaseResult
import com.jmmunoz.theblock.domain.bidding.BidValidation
import com.jmmunoz.theblock.domain.bidding.BidValidator
import com.jmmunoz.theblock.domain.model.AuctionOutcome
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.feature.bidding.BidSubmitError
import com.jmmunoz.theblock.testing.MainDispatcherRule
import com.jmmunoz.theblock.testing.TestClock
import com.jmmunoz.theblock.testing.seedJson
import com.jmmunoz.theblock.testing.vehicleDto
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VehicleDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // End times after seeding: "a" in 10 min, "b" in 70 min.
    private val lotA = vehicleDto(id = "a", currentBid = 21_000, bidCount = 11, reservePrice = 21_500, buyNowPrice = 30_000)
    private val lotB = vehicleDto(id = "b", auctionStart = "2026-03-31T10:00:00", startingBid = 9_500)

    /** Like D-0042 in the dataset: the minimum next bid already equals Buy Now. Ends in 130 min. */
    private val lotD0042 = vehicleDto(
        id = "d",
        auctionStart = "2026-03-31T11:00:00",
        currentBid = 32_000,
        bidCount = 9,
        buyNowPrice = 32_500,
    )

    /** Counts `getLots` calls, to check the screen doesn't re-fetch lots that are already loaded. */
    private class CountingApi(private val delegate: AuctionApi) : AuctionApi by delegate {
        var getLotsCalls = 0

        override suspend fun getLots(): Result<List<AuctionLotDto>> {
            getLotsCalls++
            return delegate.getLots()
        }
    }

    private class Subject(
        val repository: DefaultAuctionRepository,
        val fakeApi: FakeAuctionApi,
        val api: CountingApi,
        val validator: BidValidator,
    ) {
        fun viewModel(vehicleId: String) = VehicleDetailViewModel(vehicleId, repository, validator)
    }

    /** Real repository + fake server on virtual time, as in the inventory tests. */
    private fun TestScope.subject(failureRate: Double = 0.0): Subject {
        val clock = TestClock(testScheduler)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val fakeApi = FakeAuctionApi(
            readSeedJson = { seedJson(lotA, lotB, lotD0042) },
            clock = clock,
            validator = BidValidator(clock),
            defaultDispatcher = dispatcher,
            failureRate = failureRate,
        )
        val api = CountingApi(fakeApi)
        val repository = DefaultAuctionRepository(
            api = api,
            clock = clock,
            defaultDispatcher = dispatcher,
            scope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
        )
        return Subject(repository, fakeApi, api, BidValidator(clock))
    }

    private suspend fun ReceiveTurbine<VehicleDetailUiState>.awaitContent(): VehicleDetailUiState.Content =
        awaitItem() as VehicleDetailUiState.Content

    @Test
    fun `shows Loading then Content for the requested lot`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            assertEquals(VehicleDetailUiState.Loading, awaitItem())
            val content = awaitContent()
            assertEquals("a", content.vehicle.id)
            assertEquals("2025 Mazda CX-5 Turbo", content.vehicle.title)
            assertEquals("Mississauga, Ontario", content.vehicle.location)
            assertEquals(21_000L, content.auction.currentBid)
            assertEquals(11, content.auction.bidCount)
            assertEquals(30_000L, content.auction.buyNowPrice)
            assertEquals(ReserveStatus.NotMet, content.auction.reserveStatus)
            assertNull(content.auction.outcome)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `unknown id shows NotFound`() = runTest {
        val viewModel = subject().viewModel("missing")

        viewModel.uiState.test {
            skipItems(1) // Loading
            assertEquals(VehicleDetailUiState.NotFound, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `load failure shows Error and Retry recovers`() = runTest {
        val subject = subject(failureRate = 1.0)
        val viewModel = subject.viewModel("a")

        viewModel.uiState.test {
            assertEquals(VehicleDetailUiState.Loading, awaitItem())
            assertEquals(VehicleDetailUiState.Error, awaitItem())

            subject.fakeApi.failureRate = 0.0
            viewModel.onAction(VehicleDetailAction.Retry)

            assertEquals(VehicleDetailUiState.Loading, awaitItem())
            assertEquals("a", awaitContent().vehicle.id)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `lot flips to Expired with ReserveNotMet when its end time passes`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            skipItems(1)
            assertTrue(awaitContent().auction.isOpen)

            val afterExpiry = awaitContent() // the repository's expiry ticker wakes at "a"'s end time
            assertEquals(AuctionOutcome.ReserveNotMet, afterExpiry.auction.outcome)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `expired lot with no bids shows NoBids, and another lot expiring emits nothing`() = runTest {
        val viewModel = subject().viewModel("b")

        viewModel.uiState.test {
            skipItems(1)
            assertTrue(awaitContent().auction.isOpen)

            advanceTimeBy(11.minutes) // "a" expires; "b" is unchanged
            expectNoEvents()

            assertEquals(AuctionOutcome.NoBids, awaitContent().auction.outcome)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a bid placed through the repository updates current bid, count and reserve status`() = runTest {
        val subject = subject()
        val viewModel = subject.viewModel("a")

        viewModel.uiState.test {
            skipItems(1)
            awaitContent()

            assertTrue(subject.repository.placeBid("a", 21_500) is BidResult.Success)

            val auction = awaitContent().auction
            assertEquals(21_500L, auction.currentBid)
            assertEquals(12, auction.bidCount)
            assertEquals(ReserveStatus.Met, auction.reserveStatus)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `after Buy Now the lot stays observable as BoughtWithBuyNow`() = runTest {
        val subject = subject()
        val viewModel = subject.viewModel("a")

        viewModel.uiState.test {
            skipItems(1)
            awaitContent()

            assertTrue(subject.repository.buyNow("a") is PurchaseResult.Success)

            assertEquals(AuctionOutcome.BoughtWithBuyNow, awaitContent().auction.outcome)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `does not reload when lots are already loaded`() = runTest {
        val subject = subject()
        // Stands in for the inventory screen, which loaded the lots and keeps them observed.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { subject.repository.lots.collect {} }
        subject.repository.loadLots()

        val viewModel = subject.viewModel("a")

        viewModel.uiState.test {
            assertEquals("a", awaitContent().vehicle.id)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, subject.api.getLotsCalls)
    }

    // --- Bidding (US-4) ---

    /** Skips emissions until one matches, so tests don't depend on how many intermediate states there are. */
    private suspend fun ReceiveTurbine<VehicleDetailUiState>.awaitContentWhere(
        predicate: (VehicleDetailUiState.Content) -> Boolean,
    ): VehicleDetailUiState.Content {
        while (true) {
            val item = awaitItem()
            if (item is VehicleDetailUiState.Content && predicate(item)) return item
        }
    }

    private fun TestScope.collectEvents(viewModel: VehicleDetailViewModel): List<VehicleDetailEvent> {
        val events = mutableListOf<VehicleDetailEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.collect { events += it } }
        return events
    }

    @Test
    fun `opening the bid sheet pre-fills the minimum next bid and offers quick amounts below Buy Now`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)

            val sheet = awaitContentWhere { it.bidSheet != null }.bidSheet!!
            assertEquals("21500", sheet.amountText)
            assertEquals(21_500L, sheet.minimumBid)
            assertEquals(listOf(21_500L, 22_000L, 22_500L, 24_000L), sheet.quickAmounts)
            assertEquals(BidValidation.Valid, sheet.validation)
            assertTrue(sheet.canSubmit)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a lot with no bids pre-fills the starting bid`() = runTest {
        val viewModel = subject().viewModel("b")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)

            assertEquals("9500", awaitContentWhere { it.bidSheet != null }.bidSheet!!.amountText)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a quick amount sets the field to that total`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.QuickAmountSelected(24_000))

            val sheet = awaitContentWhere { it.bidSheet?.amountText == "24000" }.bidSheet!!
            assertEquals(BidValidation.Valid, sheet.validation)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an amount below the minimum shows TooLow and can't be submitted`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.BidAmountChanged("21000"))

            val sheet = awaitContentWhere { it.bidSheet?.amountText == "21000" }.bidSheet!!
            assertEquals(BidValidation.TooLow(21_500), sheet.validation)
            assertFalse(sheet.canSubmit)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an amount that isn't a multiple of 500 shows InvalidIncrement`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.BidAmountChanged("21750"))

            val sheet = awaitContentWhere { it.bidSheet?.amountText == "21750" }.bidSheet!!
            assertEquals(BidValidation.InvalidIncrement, sheet.validation)
            assertFalse(sheet.canSubmit)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the sheet reports the auction ended even when the amount is empty`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.BidAmountChanged(""))
            val open = awaitContentWhere { it.bidSheet?.amountText == "" }.bidSheet!!
            assertFalse(open.isAuctionEnded)

            // Left open past the end time with nothing typed: no amount to validate, but the sheet still knows.
            val ended = awaitContentWhere { it.auction.outcome != null }.bidSheet!!
            assertTrue(ended.isAuctionEnded)
            assertNull(ended.validation)
            assertFalse(ended.canSubmit)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a pasted decimal amount is kept as typed and flagged, never read as a bid 100 times larger`() = runTest {
        assertAmountRejectedAsTyped("21500.00")
    }

    @Test
    fun `a negative amount is kept as typed and flagged`() = runTest {
        assertAmountRejectedAsTyped("-500")
    }

    @Test
    fun `an amount over seven digits is kept as typed and flagged, not cut short`() = runTest {
        assertAmountRejectedAsTyped("21500000")
    }

    /** The text stays exactly as typed, nothing is validated as a bid, and submitting places nothing. */
    private suspend fun TestScope.assertAmountRejectedAsTyped(text: String) {
        val subject = subject()
        val viewModel = subject.viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.BidAmountChanged(text))

            val sheet = awaitContentWhere { it.bidSheet?.amountText == text }.bidSheet!!
            assertTrue(sheet.isInvalidAmount)
            assertNull(sheet.validation)
            assertNull(sheet.amount)
            assertFalse(sheet.canSubmit)

            viewModel.onAction(VehicleDetailAction.SubmitBid)
            advanceTimeBy(5.seconds)
            val lot = (subject.repository.lots.value as LotsState.Loaded).lots.single { it.id == "a" }
            assertEquals(21_000L, lot.auction.currentBid)
            assertNull((viewModel.uiState.value as VehicleDetailUiState.Content).buyNowDialog)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an amount at or above Buy Now opens the purchase offer instead of bidding, and Edit bid keeps the amount`() = runTest {
        val subject = subject()
        val viewModel = subject.viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.BidAmountChanged("31000"))
            assertEquals(BidValidation.MeetsBuyNow(30_000), awaitContentWhere { it.bidSheet?.amountText == "31000" }.bidSheet!!.validation)

            viewModel.onAction(VehicleDetailAction.SubmitBid)
            val withDialog = awaitContentWhere { it.buyNowDialog != null }
            assertEquals(30_000L, withDialog.buyNowDialog!!.price)
            assertTrue(withDialog.buyNowDialog!!.fromBidSheet)

            viewModel.onAction(VehicleDetailAction.DismissBuyNow)
            val back = awaitContentWhere { it.buyNowDialog == null }
            assertEquals("31000", back.bidSheet!!.amountText)
            // Nothing was placed.
            assertEquals(11, back.auction.bidCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `when the minimum equals Buy Now the pre-filled amount is a purchase and there are no quick amounts`() = runTest {
        val viewModel = subject().viewModel("d")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)

            val sheet = awaitContentWhere { it.bidSheet != null }.bidSheet!!
            assertEquals("32500", sheet.amountText)
            assertEquals(BidValidation.MeetsBuyNow(32_500), sheet.validation)
            assertEquals(emptyList<Long>(), sheet.quickAmounts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `submitting a valid bid goes submitting then closes the sheet, updates the auction and confirms`() = runTest {
        val viewModel = subject().viewModel("a")
        val events = collectEvents(viewModel)

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            awaitContentWhere { it.bidSheet != null }

            viewModel.onAction(VehicleDetailAction.SubmitBid)
            val submitting = awaitContentWhere { it.bidSheet?.isSubmitting == true }
            assertFalse(submitting.bidSheet!!.canSubmit)

            // The sheet can close one emission before the repository's update arrives; wait for both.
            val done = awaitContentWhere { it.bidSheet == null && it.auction.bidCount == 12 }
            assertEquals(21_500L, done.auction.currentBid)
            assertEquals(12, done.auction.bidCount)
            assertEquals(ReserveStatus.Met, done.auction.reserveStatus)
            assertEquals(listOf(VehicleDetailEvent.BidPlaced(21_500)), events)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a second submit while the first is in flight is ignored`() = runTest {
        val subject = subject()
        val viewModel = subject.viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.SubmitBid)
            viewModel.onAction(VehicleDetailAction.SubmitBid)

            awaitContentWhere { it.bidSheet == null && it.auction.bidCount == 12 }
            advanceTimeBy(1.seconds) // long enough for a second request to land, if one had been sent
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
        val lot = (subject.repository.lots.value as LotsState.Loaded).lots.single { it.id == "a" }
        assertEquals(12, lot.auction.bidCount)
    }

    @Test
    fun `a failed bid shows an inline error, keeps the amount and changes nothing`() = runTest {
        val subject = subject()
        val viewModel = subject.viewModel("a")
        val events = collectEvents(viewModel)

        viewModel.uiState.test {
            awaitContentWhere { true }
            subject.fakeApi.failureRate = 1.0
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            viewModel.onAction(VehicleDetailAction.SubmitBid)

            val failed = awaitContentWhere { it.bidSheet?.submitError != null }
            assertEquals(BidSubmitError.Network, failed.bidSheet!!.submitError)
            assertFalse(failed.bidSheet!!.isSubmitting)
            assertEquals("21500", failed.bidSheet!!.amountText)
            assertEquals(21_000L, failed.auction.currentBid)
            assertEquals(11, failed.auction.bidCount)
            assertEquals(emptyList<VehicleDetailEvent>(), events)

            // Editing the amount clears the stale error.
            viewModel.onAction(VehicleDetailAction.BidAmountChanged("22000"))
            assertNull(awaitContentWhere { it.bidSheet?.amountText == "22000" }.bidSheet!!.submitError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an open bid sheet switches to AuctionEnded when the lot expires`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            assertTrue(awaitContentWhere { it.bidSheet != null }.bidSheet!!.canSubmit)

            val ended = awaitContentWhere { it.auction.outcome != null } // the expiry ticker wakes at "a"'s end
            assertEquals(BidValidation.AuctionEnded, ended.bidSheet!!.validation)
            assertFalse(ended.bidSheet!!.canSubmit)
            assertEquals(emptyList<Long>(), ended.bidSheet!!.quickAmounts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- Buy Now (US-5) ---

    @Test
    fun `confirming Buy Now goes purchasing then shows the lot as bought`() = runTest {
        val viewModel = subject().viewModel("a")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBuyNow)
            val dialog = awaitContentWhere { it.buyNowDialog != null }.buyNowDialog!!
            assertEquals(30_000L, dialog.price)
            assertFalse(dialog.fromBidSheet)

            viewModel.onAction(VehicleDetailAction.ConfirmBuyNow)
            assertTrue(awaitContentWhere { it.buyNowDialog?.isPurchasing == true }.buyNowDialog!!.isPurchasing)

            val bought = awaitContentWhere { it.auction.outcome == AuctionOutcome.BoughtWithBuyNow && it.buyNowDialog == null }
            assertNull(bought.bidSheet)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Buy Now confirmed after the lot expired fails as no longer available and changes nothing`() = runTest {
        val viewModel = subject().viewModel("a")
        val events = collectEvents(viewModel)

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBuyNow)
            awaitContentWhere { it.buyNowDialog != null }

            // The buyer hesitates past the end time with the dialog open.
            awaitContentWhere { it.auction.outcome != null }
            viewModel.onAction(VehicleDetailAction.ConfirmBuyNow)

            val after = awaitContentWhere { it.buyNowDialog == null }
            assertEquals(AuctionOutcome.ReserveNotMet, after.auction.outcome)
            assertEquals(listOf(VehicleDetailEvent.PurchaseNotAvailable), events)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a Buy Now network failure closes the dialog with an error message and changes nothing`() = runTest {
        val subject = subject()
        val viewModel = subject.viewModel("a")
        val events = collectEvents(viewModel)

        viewModel.uiState.test {
            awaitContentWhere { true }
            subject.fakeApi.failureRate = 1.0
            viewModel.onAction(VehicleDetailAction.OpenBuyNow)
            viewModel.onAction(VehicleDetailAction.ConfirmBuyNow)

            val after = awaitContentWhere { it.buyNowDialog == null && it.auction.isOpen }
            assertNull(after.auction.outcome)
            assertEquals(listOf(VehicleDetailEvent.PurchaseNetworkError), events)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a Buy Now started from the bid sheet that fails closes the sheet too, so the error isn't hidden`() = runTest {
        val viewModel = subject().viewModel("d")
        val events = collectEvents(viewModel)

        viewModel.uiState.test {
            awaitContentWhere { true }
            // D-0042: the pre-filled minimum is already the Buy Now price, so submitting offers the purchase.
            viewModel.onAction(VehicleDetailAction.OpenBidSheet)
            awaitContentWhere { it.bidSheet != null }
            viewModel.onAction(VehicleDetailAction.SubmitBid)
            assertTrue(awaitContentWhere { it.buyNowDialog != null }.buyNowDialog!!.fromBidSheet)

            // The buyer hesitates past the end time, then confirms.
            awaitContentWhere { it.auction.outcome != null }
            viewModel.onAction(VehicleDetailAction.ConfirmBuyNow)

            val after = awaitContentWhere { it.buyNowDialog == null }
            assertNull(after.bidSheet)
            assertEquals(listOf(VehicleDetailEvent.PurchaseNotAvailable), events)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Buy Now is not offered for a lot without a Buy Now price`() = runTest {
        val viewModel = subject().viewModel("b")

        viewModel.uiState.test {
            awaitContentWhere { true }
            viewModel.onAction(VehicleDetailAction.OpenBuyNow)
            advanceTimeBy(1.seconds)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
