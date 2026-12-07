package com.jmmunoz.theblock.feature.inventory

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.jmmunoz.theblock.data.remote.FakeAuctionApi
import com.jmmunoz.theblock.data.repository.BidResult
import com.jmmunoz.theblock.data.repository.DefaultAuctionRepository
import com.jmmunoz.theblock.data.repository.PurchaseResult
import com.jmmunoz.theblock.domain.bidding.BidValidator
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.testing.MainDispatcherRule
import com.jmmunoz.theblock.testing.TestClock
import com.jmmunoz.theblock.testing.datasetJson
import com.jmmunoz.theblock.testing.seedJson
import com.jmmunoz.theblock.testing.vehicleDto
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // End times after seeding: "a" in 10 min, "b" in 70 min, "c" in 130 min.
    private val lotA = vehicleDto(id = "a", currentBid = 21_000, bidCount = 11, reservePrice = 21_500, buyNowPrice = 30_000)
    private val lotB = vehicleDto(id = "b", auctionStart = "2026-03-31T10:00:00", startingBid = 9_500, titleStatus = "salvage")
    private val lotC = vehicleDto(id = "c", auctionStart = "2026-03-31T11:00:00")

    private class Subject(val viewModel: InventoryViewModel, val repository: DefaultAuctionRepository, val api: FakeAuctionApi)

    /** Real repository + fake server on virtual time. The seed is out of order, so sorting is the ViewModel's doing. */
    private fun TestScope.subject(
        seed: String = seedJson(lotC, lotA, lotB),
        failureRate: Double = 0.0,
    ): Subject {
        val clock = TestClock(testScheduler)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val api = FakeAuctionApi(
            readSeedJson = { seed },
            clock = clock,
            validator = BidValidator(clock),
            defaultDispatcher = dispatcher,
            failureRate = failureRate,
        )
        val repository = DefaultAuctionRepository(
            api = api,
            clock = clock,
            defaultDispatcher = dispatcher,
            scope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
        )
        return Subject(InventoryViewModel(repository, dispatcher), repository, api)
    }

    private suspend fun ReceiveTurbine<InventoryUiState>.awaitContent(): List<VehicleCardUiModel> =
        (awaitItem() as InventoryUiState.Content).cards

    private fun List<VehicleCardUiModel>.ids() = map { it.id }

    @Test
    fun `shows Loading then every listed lot`() = runTest {
        val viewModel = subject(seed = datasetJson()).viewModel

        viewModel.uiState.test {
            assertEquals(InventoryUiState.Loading, awaitItem())
            val cards = awaitContent()
            assertEquals(200, cards.size)
            assertEquals(200, cards.ids().toSet().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `open cards are sorted ending soonest`() = runTest {
        val viewModel = subject().viewModel

        viewModel.uiState.test {
            skipItems(1) // Loading
            assertEquals(listOf("a", "b", "c"), awaitContent().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `lot past its end time is flagged Expired and sorted last`() = runTest {
        val viewModel = subject().viewModel

        viewModel.uiState.test {
            skipItems(1)
            assertFalse(awaitContent().single { it.id == "a" }.isExpired)

            val afterExpiry = awaitContent() // the repository's expiry ticker wakes at "a"'s end time
            assertEquals(listOf("b", "c", "a"), afterExpiry.ids())
            assertTrue(afterExpiry.single { it.id == "a" }.isExpired)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `expired lots sort last with the most recently ended first`() = runTest {
        val viewModel = subject().viewModel

        viewModel.uiState.test {
            skipItems(2) // Loading, first Content
            awaitContent() // "a" expired
            val cards = awaitContent() // "b" expired, an hour after "a"
            assertEquals(listOf("c", "b", "a"), cards.ids())
            assertEquals(listOf(false, true, true), cards.map { it.isExpired })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `no new state is emitted between expiries`() = runTest {
        val viewModel = subject().viewModel

        viewModel.uiState.test {
            skipItems(1)
            awaitContent()
            advanceTimeBy(9.minutes) // "a" ends 10 min after seeding
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `load failure shows Error and Retry shows Loading then Content`() = runTest {
        val subject = subject(failureRate = 1.0)

        subject.viewModel.uiState.test {
            assertEquals(InventoryUiState.Loading, awaitItem())
            assertEquals(InventoryUiState.Error, awaitItem())

            subject.api.failureRate = 0.0
            subject.viewModel.onAction(InventoryAction.Retry)

            assertEquals(InventoryUiState.Loading, awaitItem())
            assertEquals(listOf("a", "b", "c"), awaitContent().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sold lot is not listed`() = runTest {
        val subject = subject()

        subject.viewModel.uiState.test {
            skipItems(1)
            assertTrue("a" in awaitContent().ids())

            assertTrue(subject.repository.buyNow("a") is PurchaseResult.Success)

            assertEquals(listOf("b", "c"), awaitContent().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a placed bid updates the card's current bid and bid count`() = runTest {
        val subject = subject()

        subject.viewModel.uiState.test {
            skipItems(1)
            awaitContent()

            assertTrue(subject.repository.placeBid("b", 9_500) is BidResult.Success)

            val card = awaitContent().single { it.id == "b" }
            assertEquals(9_500L, card.currentBid)
            assertEquals(1, card.bidCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `card maps vehicle and auction fields`() = runTest {
        val viewModel = subject().viewModel

        viewModel.uiState.test {
            skipItems(1)
            val cards = awaitContent()

            val withBids = cards.single { it.id == "a" }
            assertEquals("2025 Mazda CX-5 Turbo", withBids.title)
            assertEquals("Mississauga, Ontario", withBids.location)
            assertEquals(24_534, withBids.odometerKm)
            assertNotNull(withBids.imageUrl)
            assertEquals(21_000L, withBids.currentBid)
            assertEquals(11, withBids.bidCount)
            assertEquals(ReserveStatus.NotMet, withBids.reserveStatus)
            assertEquals(TitleStatus.Clean, withBids.titleStatus)

            val noBids = cards.single { it.id == "b" }
            assertNull(noBids.currentBid)
            assertEquals(9_500L, noBids.startingBid)
            assertEquals(0, noBids.bidCount)
            assertEquals(ReserveStatus.NoReserve, noBids.reserveStatus)
            assertEquals(TitleStatus.Salvage, noBids.titleStatus)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
