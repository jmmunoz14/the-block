package com.jmmunoz.theblock.feature.bidding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.formatCad
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.domain.bidding.BidValidation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BidSheet(
    state: BidSheetUiState,
    onAmountChange: (String) -> Unit,
    onQuickAmount: (Long) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    // A bid in flight can't be abandoned halfway: the sheet stays until the server answers.
    val isSubmitting by rememberUpdatedState(state.isSubmitting)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !isSubmitting },
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        BidSheetContent(state, onAmountChange = onAmountChange, onQuickAmount = onQuickAmount, onSubmit = onSubmit)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BidSheetContent(
    state: BidSheetUiState,
    onAmountChange: (String) -> Unit,
    onQuickAmount: (Long) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = bidMessage(state)
    // Scrolls so a landscape phone with the keyboard open can still reach the button (D27).
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.bid_sheet_title), style = MaterialTheme.typography.titleLarge)
        Text(
            text = stringResource(R.string.bid_minimum_hint, formatCad(state.minimumBid)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = state.amountText,
            onValueChange = onAmountChange,
            label = { Text(stringResource(R.string.bid_amount_label)) },
            isError = message?.isError == true,
            supportingText = message?.let { { Text(it.text) } },
            enabled = !state.isSubmitting,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.quickAmounts.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.quickAmounts.forEach { amount ->
                    FilterChip(
                        selected = state.amount == amount,
                        onClick = { onQuickAmount(amount) },
                        enabled = !state.isSubmitting,
                        label = { Text(formatCad(amount)) },
                    )
                }
            }
        }
        SubmitButton(state, onSubmit)
    }
}

@Composable
private fun SubmitButton(state: BidSheetUiState, onSubmit: () -> Unit) {
    val validation = state.validation
    val amount = state.amount
    Button(onClick = onSubmit, enabled = state.canSubmit, modifier = Modifier.fillMaxWidth()) {
        if (state.isSubmitting) {
            val description = stringResource(R.string.bid_submitting)
            CircularProgressIndicator(
                modifier = Modifier
                    .size(20.dp)
                    .semantics { contentDescription = description },
                strokeWidth = 2.dp,
            )
        } else {
            Text(
                when {
                    validation is BidValidation.MeetsBuyNow -> stringResource(R.string.buy_now_for, formatCad(validation.price))
                    amount != null -> stringResource(R.string.bid_place_amount, formatCad(amount))
                    else -> stringResource(R.string.place_bid)
                },
            )
        }
    }
}

private data class BidMessage(val text: String, val isError: Boolean)

/**
 * An ended auction wins over everything: nothing else can be fixed by editing the amount. Then a submit
 * error, which describes what just happened, then the live validation.
 */
@Composable
private fun bidMessage(state: BidSheetUiState): BidMessage? {
    if (state.isAuctionEnded) return validationMessage(BidValidation.AuctionEnded)
    when (val error = state.submitError) {
        BidSubmitError.Network -> return BidMessage(stringResource(R.string.bid_error_network), isError = true)
        is BidSubmitError.Rejected -> validationMessage(error.reason)?.let { return it }
        null -> Unit
    }
    if (state.isInvalidAmount) return BidMessage(stringResource(R.string.amount_error_whole_dollars), isError = true)
    return state.validation?.let { validationMessage(it) }
}

@Composable
private fun validationMessage(validation: BidValidation): BidMessage? = when (validation) {
    BidValidation.Valid -> null
    is BidValidation.TooLow -> BidMessage(stringResource(R.string.bid_error_too_low, formatCad(validation.minimum)), isError = true)
    BidValidation.InvalidIncrement -> BidMessage(stringResource(R.string.bid_error_increment), isError = true)
    BidValidation.AuctionEnded -> BidMessage(stringResource(R.string.bid_error_ended), isError = true)
    // Not an error: the buyer is offered a better deal.
    is BidValidation.MeetsBuyNow -> BidMessage(stringResource(R.string.bid_meets_buy_now, formatCad(validation.price)), isError = false)
}

internal fun previewBidSheet(
    amountText: String = "21500",
    minimumBid: Long = 21_500,
    validation: BidValidation? = BidValidation.Valid,
    quickAmounts: List<Long> = listOf(21_500, 22_000, 22_500, 24_000),
    submitError: BidSubmitError? = null,
    isSubmitting: Boolean = false,
    isInvalidAmount: Boolean = false,
    isAuctionEnded: Boolean = false,
) = BidSheetUiState(
    amountText = amountText,
    minimumBid = minimumBid,
    quickAmounts = quickAmounts,
    validation = validation,
    isInvalidAmount = isInvalidAmount,
    isAuctionEnded = isAuctionEnded,
    submitError = submitError,
    isSubmitting = isSubmitting,
)

@Composable
private fun BidSheetPreview(state: BidSheetUiState) {
    PreviewTheme { BidSheetContent(state, onAmountChange = {}, onQuickAmount = {}, onSubmit = {}) }
}

@Preview(showBackground = true)
@Composable
private fun BidSheetValidPreview() {
    BidSheetPreview(previewBidSheet())
}

@Preview(showBackground = true)
@Composable
private fun BidSheetTooLowPreview() {
    BidSheetPreview(previewBidSheet(amountText = "20000", validation = BidValidation.TooLow(21_500)))
}

@Preview(showBackground = true)
@Composable
private fun BidSheetMeetsBuyNowPreview() {
    BidSheetPreview(previewBidSheet(amountText = "31000", validation = BidValidation.MeetsBuyNow(30_000)))
}

@Preview(showBackground = true)
@Composable
private fun BidSheetSubmittingPreview() {
    BidSheetPreview(previewBidSheet(isSubmitting = true))
}

@Preview(showBackground = true)
@Composable
private fun BidSheetNetworkErrorPreview() {
    BidSheetPreview(previewBidSheet(submitError = BidSubmitError.Network))
}

@Preview(showBackground = true)
@Composable
private fun BidSheetInvalidAmountPreview() {
    BidSheetPreview(previewBidSheet(amountText = "21500.00", validation = null, isInvalidAmount = true))
}

@Preview(showBackground = true)
@Composable
private fun BidSheetEndedWithEmptyAmountPreview() {
    BidSheetPreview(previewBidSheet(amountText = "", validation = null, quickAmounts = emptyList(), isAuctionEnded = true))
}
