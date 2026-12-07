package com.jmmunoz.theblock.data.repository

import com.jmmunoz.theblock.domain.bidding.BidValidation
import com.jmmunoz.theblock.domain.model.AuctionLot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The single source of truth for auction state. Every screen observes [lots]. */
interface AuctionRepository {
    /** Includes Sold lots, so an open detail screen can show the outcome; the inventory filters them out. */
    val lots: StateFlow<LotsState>

    fun observeLot(id: String): Flow<AuctionLot?>

    /** First load, and Retry after an error. */
    suspend fun loadLots()

    suspend fun placeBid(lotId: String, amount: Long): BidResult

    suspend fun buyNow(lotId: String): PurchaseResult
}

sealed interface LotsState {
    data object Loading : LotsState
    data class Error(val cause: Throwable) : LotsState
    data class Loaded(val lots: List<AuctionLot>) : LotsState
}

sealed interface BidResult {
    data class Success(val lot: AuctionLot) : BidResult
    data class Rejected(val reason: BidValidation) : BidResult
    data object NetworkError : BidResult
}

sealed interface PurchaseResult {
    data class Success(val lot: AuctionLot) : PurchaseResult
    data object NotAvailable : PurchaseResult
    data object NetworkError : PurchaseResult
}
