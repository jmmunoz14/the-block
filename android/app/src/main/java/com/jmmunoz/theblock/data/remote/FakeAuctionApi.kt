package com.jmmunoz.theblock.data.remote

import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.data.mapper.toAuction
import com.jmmunoz.theblock.data.remote.dto.AuctionJson
import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import com.jmmunoz.theblock.data.remote.dto.VehicleDto
import com.jmmunoz.theblock.data.schedule.AuctionScheduleNormalizer
import com.jmmunoz.theblock.domain.bidding.BidValidation
import com.jmmunoz.theblock.domain.bidding.BidValidator
import java.io.IOException
import java.time.LocalDateTime
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/**
 * An in-memory auction "server" seeded from the challenge dataset. It owns end times
 * (normalized once, on first access) and is the authority on bids and purchases.
 *
 * Every mutation validates and updates under one [Mutex], so concurrent requests can't
 * overwrite each other or sell a lot twice (D7). Simulated latency stays outside the lock.
 */
class FakeAuctionApi(
    private val readSeedJson: suspend () -> String,
    private val clock: Clock,
    private val validator: BidValidator,
    private val defaultDispatcher: CoroutineDispatcher,
    private val latency: Duration = 500.milliseconds,
    /** Off in the app (D15); tests raise it to exercise error paths. */
    var failureRate: Double = 0.0,
    private val random: Random = Random.Default,
) : AuctionApi {

    private val mutex = Mutex()

    /** Guarded by [mutex]. Null until seeded. */
    private var lots: MutableMap<String, AuctionLotDto>? = null

    override suspend fun getLots(): Result<List<AuctionLotDto>> {
        simulateNetwork()?.let { return Result.failure(it) }
        return try {
            transaction { lots -> Result.success(lots.values.toList()) }
        } catch (e: CancellationException) {
            // Never turn cancellation into a result: the caller is gone and the coroutine must stop.
            throw e
        } catch (e: IOException) {
            // A missing or unreadable seed asset is this fake server failing: report it like a network error, so
            // the app shows Retry instead of crashing. Nothing was seeded, so the next call tries again.
            Result.failure(e)
        } catch (e: SerializationException) {
            Result.failure(e)
        }
    }

    override suspend fun placeBid(lotId: String, amount: Long): Result<AuctionLotDto> {
        simulateNetwork()?.let { return Result.failure(it) }
        return transaction { lots ->
            val lot = lots[lotId] ?: return@transaction notAvailable(lotId)
            when (val validation = validator.validate(lot.toAuction(), amount)) {
                BidValidation.Valid -> {
                    val updated = lot.copy(
                        vehicle = lot.vehicle.copy(
                            currentBid = amount,
                            bidCount = lot.vehicle.bidCount + 1,
                        ),
                        version = lot.version + 1,
                    )
                    lots[lotId] = updated
                    Result.success(updated)
                }
                else -> Result.failure(AuctionApiException.BidRejected(validation))
            }
        }
    }

    override suspend fun buyNow(lotId: String): Result<AuctionLotDto> {
        simulateNetwork()?.let { return Result.failure(it) }
        return transaction { lots ->
            val lot = lots[lotId] ?: return@transaction notAvailable(lotId)
            val auction = lot.toAuction()
            if (auction.buyNowPrice == null || !auction.isOpenAt(clock.now())) {
                return@transaction notAvailable(lotId)
            }
            val updated = lot.copy(sold = true, version = lot.version + 1)
            lots[lotId] = updated
            Result.success(updated)
        }
    }

    /** Returns the simulated failure, if this request should fail. */
    private suspend fun simulateNetwork(): IOException? {
        delay(latency)
        val fails = failureRate > 0.0 && random.nextDouble() < failureRate
        return if (fails) IOException("Simulated network error") else null
    }

    private suspend fun <T> transaction(block: (MutableMap<String, AuctionLotDto>) -> T): T =
        mutex.withLock {
            val current = lots ?: seed().also { lots = it }
            block(current)
        }

    private suspend fun seed(): MutableMap<String, AuctionLotDto> = withContext(defaultDispatcher) {
        val vehicles = AuctionJson.decodeFromString<List<VehicleDto>>(readSeedJson())
        val endTimes = AuctionScheduleNormalizer.normalizeEndTimes(
            starts = vehicles.map { LocalDateTime.parse(it.auctionStart) },
            now = clock.now(),
        )
        vehicles.zip(endTimes) { vehicle, endsAt ->
            AuctionLotDto(vehicle = vehicle, endsAt = endsAt.toString(), sold = false, version = 0)
        }.associateByTo(LinkedHashMap()) { it.vehicle.id }
    }

    private fun notAvailable(lotId: String): Result<AuctionLotDto> =
        Result.failure(AuctionApiException.NotAvailable(lotId))
}
