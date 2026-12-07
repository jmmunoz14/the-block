package com.jmmunoz.theblock.testing

import com.jmmunoz.theblock.data.remote.AuctionApi
import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import kotlinx.coroutines.CompletableDeferred

/**
 * An [AuctionApi] whose responses the test completes by hand, so it controls the
 * order in which they arrive. Each call takes the next queued response.
 */
class ScriptedAuctionApi : AuctionApi {
    val lotsResponses = ArrayDeque<CompletableDeferred<Result<List<AuctionLotDto>>>>()
    val bidResponses = ArrayDeque<CompletableDeferred<Result<AuctionLotDto>>>()

    override suspend fun getLots(): Result<List<AuctionLotDto>> = lotsResponses.removeFirst().await()

    override suspend fun placeBid(lotId: String, amount: Long): Result<AuctionLotDto> =
        bidResponses.removeFirst().await()

    override suspend fun buyNow(lotId: String): Result<AuctionLotDto> =
        error("buyNow is not scripted")
}
