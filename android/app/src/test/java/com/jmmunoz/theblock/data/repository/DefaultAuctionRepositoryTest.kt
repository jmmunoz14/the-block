package com.jmmunoz.theblock.data.repository

import app.cash.turbine.test
import com.jmmunoz.theblock.data.remote.AuctionApi
import com.jmmunoz.theblock.data.remote.FakeAuctionApi
import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import com.jmmunoz.theblock.domain.bidding.BidValidation
import com.jmmunoz.theblock.domain.bidding.BidValidator
import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.domain.model.AuctionStatus
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.testing.ScriptedAuctionApi
import com.jmmunoz.theblock.testing.TestClock
import com.jmmunoz.theblock.testing.lotDto
import com.jmmunoz.theblock.testing.seedJson
import com.jmmunoz.theblock.testing.vehicleDto
import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultAuctionRepositoryTest {

    // "a" ends 10 min after seeding, "b" 70 min after.
    private val lotA = vehicleDto(id = "a", currentBid = 21_000, bidCount = 11, reservePrice = 21_500, buyNowPrice = 30_000)
    private val lotB = vehicleDto(id = "b", auctionStart = "2026-03-31T10:00:00", startingBid = 9_500)

    private fun TestScope.fakeApi(failureRate: Double = 0.0): FakeAuctionApi {
        val clock = TestClock(testScheduler)
        return FakeAuctionApi(
            readSeedJson = { seedJson(lotA, lotB) },
            clock = clock,
            validator = BidValidator(clock),
            defaultDispatcher = StandardTestDispatcher(testScheduler),
            failureRate = failureRate,
        )
    }

    private fun TestScope.repository(api: AuctionApi) = DefaultAuctionRepository(
        api = api,
        clock = TestClock(testScheduler),
        defaultDispatcher = StandardTestDispatcher(testScheduler),
        // Unconfined so state reaches lots.value as soon as each call returns.
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
    )

    /** Keeps the WhileSubscribed state flow active so tests can read `lots.value`. */
    private fun TestScope.subscribe(repository: AuctionRepository) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.lots.collect {} }
    }

    private fun AuctionRepository.loadedLots(): List<AuctionLot> = (lots.value as LotsState.Loaded).lots

    private fun AuctionRepository.lot(id: String): AuctionLot = lots.value.lot(id)

    private fun LotsState.lot(id: String): AuctionLot = (this as LotsState.Loaded).lots.single { it.id == id }

    private fun TestScope.loadedRepository(api: AuctionApi = fakeApi()): DefaultAuctionRepository {
        val repository = repository(api)
        subscribe(repository)
        return repository
    }

    @Test
    fun `lots go from Loading to Loaded`() = runTest {
        val repository = repository(fakeApi())

        repository.lots.test {
            assertEquals(LotsState.Loading, awaitItem())
            repository.loadLots()
            val loaded = awaitItem() as LotsState.Loaded
            assertEquals(listOf("a", "b"), loaded.lots.map { it.id })
            assertTrue(loaded.lots.all { it.auction.status == AuctionStatus.Open })
        }
    }

    @Test
    fun `load failure shows Error and retry loads the lots`() = runTest {
        val api = fakeApi(failureRate = 1.0)
        val repository = loadedRepository(api)

        repository.loadLots()
        assertTrue(repository.lots.value is LotsState.Error)

        api.failureRate = 0.0
        repository.loadLots()
        assertEquals(2, repository.loadedLots().size)
    }

    @Test
    fun `an unreadable seed asset shows Error, and retry loads the lots once it reads`() = runTest {
        var assetReadable = false
        val clock = TestClock(testScheduler)
        val api = FakeAuctionApi(
            readSeedJson = { if (assetReadable) seedJson(lotA, lotB) else throw IOException("vehicles.json missing") },
            clock = clock,
            validator = BidValidator(clock),
            defaultDispatcher = StandardTestDispatcher(testScheduler),
        )
        val repository = loadedRepository(api)

        repository.loadLots()
        assertTrue(repository.lots.value is LotsState.Error)

        assetReadable = true
        repository.loadLots()
        assertEquals(2, repository.loadedLots().size)
    }

    @Test
    fun `failed refresh keeps the lots already loaded`() = runTest {
        val api = fakeApi()
        val repository = loadedRepository(api)
        repository.loadLots()

        api.failureRate = 1.0
        repository.loadLots()

        assertEquals(2, repository.loadedLots().size)
    }

    @Test
    fun `placed bid is visible to every collector`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()

        repository.lots.test {
            assertEquals(21_000L, awaitItem().lot("a").auction.currentBid)

            val result = repository.placeBid("a", 21_500)

            assertTrue(result is BidResult.Success)
            val fromDetail = awaitItem().lot("a").auction
            assertEquals(21_500L, fromDetail.currentBid)
            assertEquals(12, fromDetail.bidCount)
            assertEquals(fromDetail, repository.lot("a").auction)
        }
    }

    @Test
    fun `bid that meets the reserve updates the reserve status`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()

        repository.placeBid("a", 21_500)

        assertEquals(ReserveStatus.Met, repository.lot("a").auction.reserveStatus)
    }

    @Test
    fun `bid that fails on the network changes nothing`() = runTest {
        val api = fakeApi()
        val repository = loadedRepository(api)
        repository.loadLots()
        val before = repository.loadedLots()

        api.failureRate = 1.0
        val result = repository.placeBid("a", 21_500)

        assertEquals(BidResult.NetworkError, result)
        assertEquals(before, repository.loadedLots())
    }

    @Test
    fun `rejected bid returns the reason and changes nothing`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()
        val before = repository.loadedLots()

        val result = repository.placeBid("a", 21_000)

        assertEquals(BidResult.Rejected(BidValidation.TooLow(21_500)), result)
        assertEquals(before, repository.loadedLots())
    }

    @Test
    fun `Buy Now marks the lot Sold and it stays observable by id`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()

        val result = repository.buyNow("a")

        assertTrue(result is PurchaseResult.Success)
        assertEquals(AuctionStatus.Sold, repository.lot("a").auction.status)
        assertEquals(listOf("a", "b"), repository.loadedLots().map { it.id })
    }

    @Test
    fun `Buy Now on a sold lot returns NotAvailable`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()
        repository.buyNow("a")

        assertEquals(PurchaseResult.NotAvailable, repository.buyNow("a"))
    }

    @Test
    fun `Buy Now that fails on the network changes nothing`() = runTest {
        val api = fakeApi()
        val repository = loadedRepository(api)
        repository.loadLots()

        api.failureRate = 1.0

        assertEquals(PurchaseResult.NetworkError, repository.buyNow("a"))
        assertEquals(AuctionStatus.Open, repository.lot("a").auction.status)
    }

    @Test
    fun `stale bid response never overwrites a newer version`() = runTest {
        val api = ScriptedAuctionApi()
        val repository = loadedRepository(api)
        api.lotsResponses += CompletableDeferred(Result.success(listOf(lotDto(vehicle = lotA))))
        repository.loadLots()

        val first = CompletableDeferred<Result<AuctionLotDto>>()
        val second = CompletableDeferred<Result<AuctionLotDto>>()
        api.bidResponses += first
        api.bidResponses += second
        launch { repository.placeBid("a", 21_500) }
        launch { repository.placeBid("a", 22_000) }
        runCurrent()

        // The newer response (version 2) arrives before the older one (version 1).
        second.complete(Result.success(lotDto(vehicle = lotA.copy(currentBid = 22_000, bidCount = 13), version = 2)))
        runCurrent()
        first.complete(Result.success(lotDto(vehicle = lotA.copy(currentBid = 21_500, bidCount = 12), version = 1)))
        runCurrent()

        val auction = repository.lot("a").auction
        assertEquals(22_000L, auction.currentBid)
        assertEquals(2L, auction.version)
    }

    @Test
    fun `refresh with an older version keeps the newer lot`() = runTest {
        val api = ScriptedAuctionApi()
        val repository = loadedRepository(api)
        api.lotsResponses += CompletableDeferred(Result.success(listOf(lotDto(vehicle = lotA, version = 0))))
        repository.loadLots()
        api.bidResponses += CompletableDeferred(
            Result.success(lotDto(vehicle = lotA.copy(currentBid = 22_000, bidCount = 13), version = 2)),
        )
        repository.placeBid("a", 22_000)

        api.lotsResponses += CompletableDeferred(
            Result.success(listOf(lotDto(vehicle = lotA.copy(currentBid = 21_500, bidCount = 12), version = 1))),
        )
        repository.loadLots()

        assertEquals(22_000L, repository.lot("a").auction.currentBid)
    }

    @Test
    fun `lot flips to Expired when its end time passes, without a refresh`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()
        val endsAt = repository.lot("a").auction.endsAt
        val untilEnd = Duration.between(TestClock(testScheduler).now(), endsAt).toMillis()

        advanceTimeBy(untilEnd)
        runCurrent()

        assertEquals(AuctionStatus.Expired, repository.lot("a").auction.status)
        assertEquals(AuctionStatus.Open, repository.lot("b").auction.status)
    }

    @Test
    fun `lots emit only when an auction ends, not every second`() = runTest {
        val repository = repository(fakeApi())

        repository.lots.test {
            assertEquals(LotsState.Loading, awaitItem())
            repository.loadLots()
            val loaded = awaitItem() as LotsState.Loaded
            val endsAt = loaded.lots.first { it.id == "a" }.auction.endsAt
            val untilEnd = Duration.between(TestClock(testScheduler).now(), endsAt).toMillis()

            advanceTimeBy(untilEnd - 1)
            expectNoEvents()

            advanceTimeBy(1)
            runCurrent()
            val expired = awaitItem() as LotsState.Loaded
            assertEquals(AuctionStatus.Expired, expired.lots.first { it.id == "a" }.auction.status)
            expectNoEvents()
        }
    }

    @Test
    fun `bid after expiry is rejected as ended`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()
        advanceTimeBy(Duration.ofMinutes(10).toMillis())

        assertEquals(BidResult.Rejected(BidValidation.AuctionEnded), repository.placeBid("a", 21_500))
    }

    @Test
    fun `sold lot stays Sold after its end time passes`() = runTest {
        val repository = loadedRepository()
        repository.loadLots()
        repository.buyNow("a")

        advanceTimeBy(Duration.ofHours(2).toMillis())
        runCurrent()

        assertEquals(AuctionStatus.Sold, repository.lot("a").auction.status)
    }
}
