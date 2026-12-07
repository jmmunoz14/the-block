package com.jmmunoz.theblock.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jmmunoz.theblock.VehicleDetailDestination
import com.jmmunoz.theblock.core.format.DollarInput
import com.jmmunoz.theblock.core.format.dollarsOrNull
import com.jmmunoz.theblock.core.format.parseWholeDollars
import com.jmmunoz.theblock.data.repository.AuctionRepository
import com.jmmunoz.theblock.data.repository.BidResult
import com.jmmunoz.theblock.data.repository.LotsState
import com.jmmunoz.theblock.data.repository.PurchaseResult
import com.jmmunoz.theblock.domain.bidding.BidRules
import com.jmmunoz.theblock.domain.bidding.BidValidation
import com.jmmunoz.theblock.domain.bidding.BidValidator
import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.feature.bidding.BidSheetUiState
import com.jmmunoz.theblock.feature.bidding.BidSubmitError
import com.jmmunoz.theblock.feature.bidding.BuyNowDialogUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class VehicleDetailViewModel internal constructor(
    private val vehicleId: String,
    private val repository: AuctionRepository,
    private val validator: BidValidator,
) : ViewModel() {

    // `toRoute` needs a real Bundle, so JVM tests pass the id through the primary constructor instead.
    @Inject
    constructor(savedStateHandle: SavedStateHandle, repository: AuctionRepository, validator: BidValidator) :
        this(savedStateHandle.toRoute<VehicleDetailDestination>().vehicleId, repository, validator)

    /** The buyer's in-progress input. Auction data always comes from the repository (D24). */
    private val bidding = MutableStateFlow(BiddingState())

    private val _events = Channel<VehicleDetailEvent>(Channel.BUFFERED)
    val events: Flow<VehicleDetailEvent> = _events.receiveAsFlow()

    // Reads the whole lots state, not one lot, so Loading, Error and NotFound stay distinct. The repository
    // emits only on load, mutation or expiry (D4), so finding one lot in 200 per emission is cheap. Every
    // emission re-validates the bid draft, so an open sheet switches to AuctionEnded when the lot expires.
    val uiState: StateFlow<VehicleDetailUiState> = combine(repository.lots, bidding) { lots, bidding ->
        lots.toDetailState(bidding)
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VehicleDetailUiState.Loading)

    init {
        // Coming from the list, the lots are already loaded. After process death this screen can be the
        // first one restored, so it loads them itself (D22).
        if (repository.lots.value !is LotsState.Loaded) load()
    }

    fun onAction(action: VehicleDetailAction) {
        when (action) {
            VehicleDetailAction.Retry -> load()
            VehicleDetailAction.OpenBidSheet -> openBidSheet()
            VehicleDetailAction.DismissBidSheet -> updateSheet { if (it.isSubmitting) it else null }
            // Kept exactly as typed: invalid input is flagged in the sheet, never rewritten into another amount.
            is VehicleDetailAction.BidAmountChanged -> setAmount(action.text)
            is VehicleDetailAction.QuickAmountSelected -> setAmount(action.amount.toString())
            VehicleDetailAction.SubmitBid -> submitBid()
            VehicleDetailAction.OpenBuyNow -> openBuyNow()
            VehicleDetailAction.ConfirmBuyNow -> confirmBuyNow()
            VehicleDetailAction.DismissBuyNow -> bidding.update { state ->
                if (state.buyNow?.isPurchasing == true) state else state.copy(buyNow = null)
            }
        }
    }

    private fun load() {
        viewModelScope.launch { repository.loadLots() }
    }

    private fun currentLot(): AuctionLot? =
        (repository.lots.value as? LotsState.Loaded)?.lots?.find { it.id == vehicleId }

    private fun openBidSheet() {
        val auction = currentLot()?.auction ?: return
        if (auction.outcome != null) return
        bidding.update { it.copy(sheet = BidDraft(amountText = auction.minimumNextBid.toString())) }
    }

    private fun setAmount(text: String) = updateSheet { sheet ->
        if (sheet.isSubmitting) sheet else sheet.copy(amountText = text, submitError = null)
    }

    private fun submitBid() {
        val auction = currentLot()?.auction ?: return
        val sheet = bidding.value.sheet ?: return
        if (sheet.isSubmitting) return
        val amount = parseWholeDollars(sheet.amountText).dollarsOrNull ?: return
        when (val validation = validator.validate(auction, amount)) {
            BidValidation.Valid -> placeBid(amount)
            is BidValidation.MeetsBuyNow -> showBuyNow(validation.price, fromBidSheet = true)
            // The button is disabled for these; the inline message already explains why.
            else -> Unit
        }
    }

    private fun placeBid(amount: Long) {
        if (!markSheetSubmitting()) return
        viewModelScope.launch {
            when (val result = repository.placeBid(vehicleId, amount)) {
                is BidResult.Success -> {
                    bidding.update { it.copy(sheet = null) }
                    _events.send(VehicleDetailEvent.BidPlaced(amount))
                }
                is BidResult.Rejected -> {
                    val reason = result.reason
                    if (reason is BidValidation.MeetsBuyNow) {
                        bidding.update { state ->
                            state.copy(
                                sheet = state.sheet?.copy(isSubmitting = false),
                                buyNow = BuyNowDraft(reason.price, fromBidSheet = true),
                            )
                        }
                    } else {
                        failSubmit(BidSubmitError.Rejected(reason))
                    }
                }
                BidResult.NetworkError -> failSubmit(BidSubmitError.Network)
            }
        }
    }

    /** Flips the sheet to submitting in one atomic step, so a double tap places only one bid. */
    private fun markSheetSubmitting(): Boolean {
        var started = false
        bidding.update { state ->
            val sheet = state.sheet
            started = sheet != null && !sheet.isSubmitting
            if (sheet != null && started) state.copy(sheet = sheet.copy(isSubmitting = true, submitError = null)) else state
        }
        return started
    }

    private fun failSubmit(error: BidSubmitError) = updateSheet { it.copy(isSubmitting = false, submitError = error) }

    private fun openBuyNow() {
        val auction = currentLot()?.auction ?: return
        val price = auction.buyNowPrice ?: return
        if (auction.outcome != null) return
        showBuyNow(price, fromBidSheet = false)
    }

    private fun showBuyNow(price: Long, fromBidSheet: Boolean) {
        bidding.update { it.copy(buyNow = BuyNowDraft(price, fromBidSheet)) }
    }

    private fun confirmBuyNow() {
        var started = false
        bidding.update { state ->
            val buyNow = state.buyNow
            started = buyNow != null && !buyNow.isPurchasing
            if (buyNow != null && started) state.copy(buyNow = buyNow.copy(isPurchasing = true)) else state
        }
        if (!started) return
        // No client-side expiry check here: the server decides, and a lot that ended or sold in the meantime
        // comes back as NotAvailable (US-5).
        viewModelScope.launch {
            when (repository.buyNow(vehicleId)) {
                is PurchaseResult.Success -> bidding.value = BiddingState()
                PurchaseResult.NotAvailable -> failPurchase(VehicleDetailEvent.PurchaseNotAvailable)
                PurchaseResult.NetworkError -> failPurchase(VehicleDetailEvent.PurchaseNetworkError)
            }
        }
    }

    /**
     * Closes the dialog and also a bid sheet the purchase started from: the error is a snackbar on the
     * screen, and a sheet left open would cover it.
     */
    private suspend fun failPurchase(event: VehicleDetailEvent) {
        bidding.value = BiddingState()
        _events.send(event)
    }

    /** Applies [transform] to an open sheet; returning null closes it. */
    private fun updateSheet(transform: (BidDraft) -> BidDraft?) {
        bidding.update { state -> state.sheet?.let { state.copy(sheet = transform(it)) } ?: state }
    }

    private fun LotsState.toDetailState(bidding: BiddingState): VehicleDetailUiState = when (this) {
        LotsState.Loading -> VehicleDetailUiState.Loading
        is LotsState.Error -> VehicleDetailUiState.Error
        is LotsState.Loaded -> lots.find { it.id == vehicleId }?.toContent(bidding) ?: VehicleDetailUiState.NotFound
    }

    private fun AuctionLot.toContent(bidding: BiddingState) = VehicleDetailUiState.Content(
        vehicle = VehicleDetailUiModel(
            id = id,
            title = vehicle.displayTitle,
            lot = vehicle.lot,
            vin = vehicle.vin,
            imageUrls = vehicle.imageUrls,
            engine = vehicle.engine,
            transmission = vehicle.transmission,
            drivetrain = vehicle.drivetrain,
            fuelType = vehicle.fuelType,
            odometerKm = vehicle.odometerKm,
            exteriorColor = vehicle.exteriorColor,
            interiorColor = vehicle.interiorColor,
            bodyStyle = vehicle.bodyStyle,
            conditionGrade = vehicle.conditionGrade,
            conditionReport = vehicle.conditionReport,
            damageNotes = vehicle.damageNotes,
            titleStatus = vehicle.titleStatus,
            dealership = vehicle.sellingDealership,
            location = "${vehicle.city}, ${vehicle.province}",
        ),
        auction = AuctionPanelUiModel(
            currentBid = auction.currentBid,
            startingBid = auction.startingBid,
            bidCount = auction.bidCount,
            endsAt = auction.endsAt,
            reserveStatus = auction.reserveStatus,
            buyNowPrice = auction.buyNowPrice,
            outcome = auction.outcome,
        ),
        bidSheet = bidding.sheet?.let { draft ->
            val minimum = auction.minimumNextBid
            val input = parseWholeDollars(draft.amountText)
            BidSheetUiState(
                amountText = draft.amountText,
                minimumBid = minimum,
                quickAmounts = if (auction.outcome == null) BidRules.quickBidAmounts(minimum, auction.buyNowPrice) else emptyList(),
                validation = input.dollarsOrNull?.let { validator.validate(auction, it) },
                isInvalidAmount = input == DollarInput.Invalid,
                isAuctionEnded = auction.outcome != null,
                submitError = draft.submitError,
                isSubmitting = draft.isSubmitting,
            )
        },
        buyNowDialog = bidding.buyNow?.let { BuyNowDialogUiState(it.price, it.fromBidSheet, it.isPurchasing) },
    )
}

private data class BiddingState(
    val sheet: BidDraft? = null,
    val buyNow: BuyNowDraft? = null,
)

private data class BidDraft(
    val amountText: String,
    val isSubmitting: Boolean = false,
    val submitError: BidSubmitError? = null,
)

private data class BuyNowDraft(
    val price: Long,
    val fromBidSheet: Boolean,
    val isPurchasing: Boolean = false,
)

/** Whole dollars; seven digits is far above any lot and always fits in a Long. */
