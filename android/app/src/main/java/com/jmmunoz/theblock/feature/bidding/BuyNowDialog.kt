package com.jmmunoz.theblock.feature.bidding

import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.formatCad
import com.jmmunoz.theblock.core.ui.PreviewTheme

/** Buy Now always asks first (US-5). Opened from the bid sheet, the way back is "Edit bid", never "bid anyway" (D6). */
@Composable
fun BuyNowDialog(
    state: BuyNowDialogUiState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        // Ignored while purchasing, so the dialog can't vanish with the request in flight.
        onDismissRequest = { if (!state.isPurchasing) onDismiss() },
        title = { Text(stringResource(R.string.buy_now_dialog_title, formatCad(state.price))) },
        text = { Text(stringResource(R.string.buy_now_dialog_text)) },
        confirmButton = {
            Button(onClick = onConfirm, enabled = !state.isPurchasing) {
                if (state.isPurchasing) {
                    val description = stringResource(R.string.buy_now_purchasing)
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(20.dp)
                            .semantics { contentDescription = description },
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(stringResource(R.string.buy_now_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isPurchasing) {
                Text(stringResource(if (state.fromBidSheet) R.string.buy_now_edit_bid else R.string.buy_now_cancel))
            }
        },
    )
}

@Preview
@Composable
private fun BuyNowDialogPreview() {
    PreviewTheme {
        BuyNowDialog(BuyNowDialogUiState(price = 30_000, fromBidSheet = false, isPurchasing = false), onConfirm = {}, onDismiss = {})
    }
}

@Preview
@Composable
private fun BuyNowDialogFromBidPurchasingPreview() {
    PreviewTheme {
        BuyNowDialog(BuyNowDialogUiState(price = 30_000, fromBidSheet = true, isPurchasing = true), onConfirm = {}, onDismiss = {})
    }
}
