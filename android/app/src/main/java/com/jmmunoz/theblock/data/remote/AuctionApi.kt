package com.jmmunoz.theblock.data.remote

import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto

/**
 * The network boundary. Failures are an [AuctionApiException] (the server said no)
 * or an `IOException` (the request didn't get through).
 */
interface AuctionApi {
    suspend fun getLots(): Result<List<AuctionLotDto>>
    suspend fun placeBid(lotId: String, amount: Long): Result<AuctionLotDto>
    suspend fun buyNow(lotId: String): Result<AuctionLotDto>
}
