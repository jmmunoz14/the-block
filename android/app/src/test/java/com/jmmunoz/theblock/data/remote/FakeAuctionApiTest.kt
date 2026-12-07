package com.jmmunoz.theblock.data.remote

import com.jmmunoz.theblock.core.clock.DeviceClock
import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import com.jmmunoz.theblock.data.remote.dto.VehicleDto
import com.jmmunoz.theblock.domain.bidding.BidValidation
import com.jmmunoz.theblock.domain.bidding.BidValidator
import com.jmmunoz.theblock.testing.NOW
import com.jmmunoz.theblock.testing.TestClock
import com.jmmunoz.theblock.testing.seedJson
import com.jmmunoz.theblock.testing.vehicleDto
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeAuctionApiTest {

    private val withBids = vehicleDto(id = "a", currentBid = 21_000, bidCount = 11, buyNowPrice = 30_000)
    private val withoutBuyNow = vehicleDto(id = "b", auctionStart = "2026-03-31T10:00:00", startingBid = 9_500)

    private fun TestScope.api(vararg vehicles: VehicleDto = arrayOf(withBids, withoutBuyNow)): FakeAuctionApi {
        val clock = TestClock(testScheduler)
        return FakeAuctionApi(
            readSeedJson = { seedJson(*vehicles) },
            clock = clock,
            validator = BidValidator(clock),
            defaultDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    private suspend fun FakeAuctionApi.lot(id: String): AuctionLotDto =
        getLots().getOrThrow().single { it.vehicle.id == id }

    private fun TestScope.apiReading(readSeedJson: suspend () -> String): FakeAuctionApi {
        val clock = TestClock(testScheduler)
        return FakeAuctionApi(
            readSeedJson = readSeedJson,
            clock = clock,
            validator = BidValidator(clock),
            defaultDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    @Test
    fun `getLots reports an unreadable seed asset as a failure instead of throwing`() = runTest {
        val result = apiReading { throw FileNotFoundException("vehicles.json") }.getLots()

        assertTrue(result.exceptionOrNull() is FileNotFoundException)
    }

    @Test
    fun `getLots reports a seed that fails to decode as a failure instead of throwing`() = runTest {
        val result = apiReading { "not json" }.getLots()

        assertTrue(result.exceptionOrNull() is SerializationException)
    }

    @Test
    fun `getLots seeds on the next call after a failed read`() = runTest {
        var reads = 0
        val api = apiReading {
            reads++
            if (reads == 1) throw IOException("asset busy") else seedJson(withBids, withoutBuyNow)
        }

        assertTrue(api.getLots().isFailure)
        assertEquals(listOf("a", "b"), api.getLots().getOrThrow().map { it.vehicle.id })
    }

    @Test
    fun `cancelling getLots while seeding cancels instead of returning a failure`() = runTest {
        val api = apiReading { awaitCancellation() }

        val call = async { api.getLots() }
        advanceTimeBy(1.minutes)
        call.cancel()

        assertTrue(call.isCancelled)
        assertTrue(runCatching { call.await() }.exceptionOrNull() is CancellationException)
    }

    @Test
    fun `getLots returns every lot with normalized end times at version 0 after the latency`() = runTest {
        val lots = api().getLots().getOrThrow()

        assertEquals(500L, currentTime)
        assertEquals(listOf("a", "b"), lots.map { it.vehicle.id })
        assertTrue(lots.all { it.version == 0L && !it.sold })
        // Seeded at the end of the first request's latency.
        val seededAt = NOW.plusMillis(500)
        assertEquals(seededAt + Duration.ofMinutes(10), Instant.parse(lots[0].endsAt))
        assertEquals(seededAt + Duration.ofMinutes(70), Instant.parse(lots[1].endsAt))
    }

    @Test
    fun `valid bid updates current bid, bid count and version`() = runTest {
        val api = api()

        val updated = api.placeBid("a", 21_500).getOrThrow()

        assertEquals(21_500L, updated.vehicle.currentBid)
        assertEquals(12, updated.vehicle.bidCount)
        assertEquals(1L, updated.version)
        assertEquals(updated, api.lot("a"))
    }

    @Test
    fun `bid below minimum is rejected with TooLow and changes nothing`() = runTest {
        val api = api()

        val error = api.placeBid("a", 21_000).exceptionOrNull()

        assertEquals(BidValidation.TooLow(21_500), (error as AuctionApiException.BidRejected).reason)
        assertEquals(0L, api.lot("a").version)
        assertEquals(21_000L, api.lot("a").vehicle.currentBid)
    }

    @Test
    fun `bid that is not a multiple of 500 is rejected with InvalidIncrement`() = runTest {
        val error = api().placeBid("a", 21_750).exceptionOrNull()

        assertEquals(BidValidation.InvalidIncrement, (error as AuctionApiException.BidRejected).reason)
    }

    @Test
    fun `bid reaching Buy Now is rejected with MeetsBuyNow and is not placed`() = runTest {
        val api = api()

        val error = api.placeBid("a", 30_000).exceptionOrNull()

        assertEquals(BidValidation.MeetsBuyNow(30_000), (error as AuctionApiException.BidRejected).reason)
        assertEquals(21_000L, api.lot("a").vehicle.currentBid)
    }

    @Test
    fun `bid after the auction ends is rejected with AuctionEnded`() = runTest {
        val api = api()
        api.getLots()
        advanceTimeBy(10.minutes)

        val error = api.placeBid("a", 21_500).exceptionOrNull()

        assertEquals(BidValidation.AuctionEnded, (error as AuctionApiException.BidRejected).reason)
    }

    @Test
    fun `bid on an unknown lot fails as not available`() = runTest {
        assertTrue(api().placeBid("missing", 21_500).exceptionOrNull() is AuctionApiException.NotAvailable)
    }

    @Test
    fun `Buy Now marks the lot sold and increments its version`() = runTest {
        val api = api()

        val sold = api.buyNow("a").getOrThrow()

        assertTrue(sold.sold)
        assertEquals(1L, sold.version)
        assertEquals(sold, api.lot("a"))
    }

    @Test
    fun `Buy Now on a sold lot fails as not available`() = runTest {
        val api = api()
        api.buyNow("a")

        assertTrue(api.buyNow("a").exceptionOrNull() is AuctionApiException.NotAvailable)
    }

    @Test
    fun `Buy Now without a Buy Now price fails as not available`() = runTest {
        assertTrue(api().buyNow("b").exceptionOrNull() is AuctionApiException.NotAvailable)
    }

    @Test
    fun `Buy Now after the auction ends fails as not available and changes nothing`() = runTest {
        val api = api()
        api.getLots()
        advanceTimeBy(10.minutes)

        assertTrue(api.buyNow("a").exceptionOrNull() is AuctionApiException.NotAvailable)
        assertEquals(false, api.lot("a").sold)
    }

    @Test
    fun `simulated network failure returns an IOException and changes nothing`() = runTest {
        val api = api()
        api.failureRate = 1.0

        assertTrue(api.getLots().exceptionOrNull() is IOException)
        assertTrue(api.placeBid("a", 21_500).exceptionOrNull() is IOException)
        assertTrue(api.buyNow("a").exceptionOrNull() is IOException)

        api.failureRate = 0.0
        val lot = api.lot("a")
        assertEquals(0L, lot.version)
        assertEquals(21_000L, lot.vehicle.currentBid)
        assertEquals(false, lot.sold)
    }

    @Test
    fun `two concurrent Buy Now calls on the same lot - exactly one succeeds`() = runTest {
        val api = api()

        val results = listOf(async { api.buyNow("a") }, async { api.buyNow("a") }).awaitAll()

        assertEquals(1, results.count { it.isSuccess })
        assertTrue(results.single { it.isFailure }.exceptionOrNull() is AuctionApiException.NotAvailable)
        assertEquals(1L, api.lot("a").version)
    }

    @Test
    fun `two concurrent bids at the same amount - one succeeds, the other is TooLow`() = runTest {
        val api = api()

        val results = listOf(async { api.placeBid("a", 21_500) }, async { api.placeBid("a", 21_500) }).awaitAll()

        assertEquals(1, results.count { it.isSuccess })
        val rejection = results.single { it.isFailure }.exceptionOrNull() as AuctionApiException.BidRejected
        assertEquals(BidValidation.TooLow(22_000), rejection.reason)
        assertEquals(12, api.lot("a").vehicle.bidCount)
    }

    @Test
    fun `bid arriving after a Buy Now is rejected as ended`() = runTest {
        val api = api()

        val buy = async { api.buyNow("a") }
        val bid = async { api.placeBid("a", 21_500) }

        assertTrue(buy.await().isSuccess)
        val rejection = bid.await().exceptionOrNull() as AuctionApiException.BidRejected
        assertEquals(BidValidation.AuctionEnded, rejection.reason)
        assertEquals(21_000L, api.lot("a").vehicle.currentBid)
    }

    @Test
    fun `bid arriving before a Buy Now succeeds and is ordered before the sale`() = runTest {
        val api = api()

        val bid = async { api.placeBid("a", 21_500) }
        val buy = async { api.buyNow("a") }

        val bidVersion = bid.await().getOrThrow().version
        val soldVersion = buy.await().getOrThrow().version
        assertTrue(bidVersion < soldVersion)
        val final = api.lot("a")
        assertTrue(final.sold)
        assertEquals(21_500L, final.vehicle.currentBid)
    }

    @Test
    fun `many parallel Buy Now calls on real threads sell the lot exactly once`() = runTest {
        // runTest is single-threaded, so this is the test that really contends for the Mutex.
        val api = FakeAuctionApi(
            readSeedJson = { seedJson(withBids) },
            clock = DeviceClock,
            validator = BidValidator(DeviceClock),
            defaultDispatcher = Dispatchers.Default,
            latency = 0.milliseconds,
        )

        val results = withContext(Dispatchers.Default) {
            List(50) { async { api.buyNow("a") } }.awaitAll()
        }

        assertEquals(1, results.count { it.isSuccess })
        assertEquals(1L, api.lot("a").version)
    }
}
