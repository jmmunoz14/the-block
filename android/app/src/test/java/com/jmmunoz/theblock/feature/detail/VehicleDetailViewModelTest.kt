package com.jmmunoz.theblock.feature.detail

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.jmmunoz.theblock.data.remote.AuctionApi
import com.jmmunoz.theblock.data.remote.FakeAuctionApi
import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import com.jmmunoz.theblock.data.repository.BidResult
import com.jmmunoz.theblock.data.repository.DefaultAuctionRepository
import com.jmmunoz.theblock.data.repository.PurchaseResult
import com.jmmunoz.theblock.domain.bidding.BidValidator
import com.jmmunoz.theblock.domain.model.AuctionOutcome
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.testing.MainDispatcherRule
import com.jmmunoz.theblock.testing.TestClock
import com.jmmunoz.theblock.testing.seedJson
import com.jmmunoz.theblock.testing.vehicleDto
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
    ) {
        fun viewModel(vehicleId: String) = VehicleDetailViewModel(vehicleId, repository)
    }

    /** Real repository + fake server on virtual time, as in the inventory tests. */
    private fun TestScope.subject(failureRate: Double = 0.0): Subject {
        val clock = TestClock(testScheduler)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val fakeApi = FakeAuctionApi(
            readSeedJson = { seedJson(lotA, lotB) },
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
        return Subject(repository, fakeApi, api)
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
}
