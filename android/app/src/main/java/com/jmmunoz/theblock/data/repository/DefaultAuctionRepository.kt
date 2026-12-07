package com.jmmunoz.theblock.data.repository

import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.core.di.ApplicationScope
import com.jmmunoz.theblock.core.di.DefaultDispatcher
import com.jmmunoz.theblock.data.mapper.toDomain
import com.jmmunoz.theblock.data.remote.AuctionApi
import com.jmmunoz.theblock.data.remote.AuctionApiException
import com.jmmunoz.theblock.domain.bidding.BidValidation
import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.domain.model.AuctionStatus
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class DefaultAuctionRepository @Inject constructor(
    private val api: AuctionApi,
    private val clock: Clock,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    @ApplicationScope scope: CoroutineScope,
) : AuctionRepository {

    /** Lots as the server last returned them (status Open or Sold), in dataset order. Null until loaded. */
    private val serverLots = MutableStateFlow<Map<String, AuctionLot>?>(null)
    private val loadError = MutableStateFlow<Throwable?>(null)

    private val now: Flow<Instant> = serverLots
        .map { lots -> lots?.values?.map { it.auction.endsAt }?.sorted().orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { endTimes -> expiryTicks(endTimes, clock) }

    override val lots: StateFlow<LotsState> =
        combine(serverLots, loadError, now) { lots, error, now ->
            when {
                lots != null -> LotsState.Loaded(lots.values.map { it.withStatusAt(now) })
                error != null -> LotsState.Error(error)
                else -> LotsState.Loading
            }
        }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), LotsState.Loading)

    override fun observeLot(id: String): Flow<AuctionLot?> = lots
        .map { state -> (state as? LotsState.Loaded)?.lots?.find { it.id == id } }
        .distinctUntilChanged()

    override suspend fun loadLots() {
        loadError.value = null
        api.getLots()
            .onSuccess { dtos ->
                val incoming = withContext(defaultDispatcher) { dtos.map { it.toDomain() } }
                applyIfNewer(incoming)
            }
            .onFailure { error ->
                // A failed refresh keeps the lots already shown.
                if (serverLots.value == null) loadError.value = error
            }
    }

    override suspend fun placeBid(lotId: String, amount: Long): BidResult =
        api.placeBid(lotId, amount).fold(
            onSuccess = { dto ->
                val lot = dto.toDomain()
                applyIfNewer(listOf(lot))
                BidResult.Success(lot)
            },
            onFailure = { error ->
                when (error) {
                    is AuctionApiException.BidRejected -> BidResult.Rejected(error.reason)
                    is AuctionApiException.NotAvailable -> BidResult.Rejected(BidValidation.AuctionEnded)
                    else -> BidResult.NetworkError
                }
            },
        )

    override suspend fun buyNow(lotId: String): PurchaseResult =
        api.buyNow(lotId).fold(
            onSuccess = { dto ->
                val lot = dto.toDomain()
                applyIfNewer(listOf(lot))
                PurchaseResult.Success(lot)
            },
            onFailure = { error ->
                when (error) {
                    is AuctionApiException -> PurchaseResult.NotAvailable
                    else -> PurchaseResult.NetworkError
                }
            },
        )

    /** Atomic, and never lets a late response replace a newer version of a lot (D7). */
    private fun applyIfNewer(incoming: List<AuctionLot>) {
        serverLots.update { current ->
            val merged = LinkedHashMap(current.orEmpty())
            for (lot in incoming) {
                val existing = merged[lot.id]
                if (existing == null || lot.auction.version > existing.auction.version) {
                    merged[lot.id] = lot
                }
            }
            merged
        }
    }

    private fun AuctionLot.withStatusAt(now: Instant): AuctionLot =
        if (auction.status == AuctionStatus.Open && !auction.isOpenAt(now)) {
            copy(auction = auction.copy(status = AuctionStatus.Expired))
        } else {
            this
        }
}
