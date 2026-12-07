package com.jmmunoz.theblock.feature.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.formatCad
import com.jmmunoz.theblock.core.ui.AuctionCountdown
import com.jmmunoz.theblock.core.ui.ExpiredBadge
import com.jmmunoz.theblock.core.ui.PreviewNow
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.core.ui.ReserveBadge
import com.jmmunoz.theblock.domain.model.AuctionOutcome
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.feature.detail.AuctionPanelUiModel
import java.time.Duration

/**
 * The pinned bottom panel: price, bids, time left, reserve and the actions. What it shows comes from
 * the repository's status, so it switches to Expired at `endsAt` with the screen open.
 */
@Composable
fun AuctionPanel(
    auction: AuctionPanelUiModel,
    onBidClick: () -> Unit,
    onBuyNowClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Shadow only: tonal elevation would tint the panel blue through surfaceTint (the primary color).
    Surface(modifier = modifier.fillMaxWidth(), shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (auction.outcome) {
                null -> OpenSummary(auction)
                AuctionOutcome.BoughtWithBuyNow -> BoughtSummary(auction)
                else -> EndedSummary(auction, auction.outcome)
            }
            if (auction.outcome != AuctionOutcome.BoughtWithBuyNow) {
                Actions(auction, onBidClick = onBidClick, onBuyNowClick = onBuyNowClick)
            }
        }
    }
}

@Composable
private fun OpenSummary(auction: AuctionPanelUiModel) {
    Row(verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(if (auction.currentBid == null) R.string.panel_starting_bid else R.string.panel_current_bid),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatCad(auction.currentBid ?: auction.startingBid),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            BidCount(auction.bidCount)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.vehicle_time_left),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Only the countdown reads the ticking time, so the panel never recomposes on a tick.
                AuctionCountdown(endsAt = auction.endsAt, style = MaterialTheme.typography.titleMedium)
            }
            ReserveBadge(auction.reserveStatus)
        }
    }
}

@Composable
private fun EndedSummary(auction: AuctionPanelUiModel, outcome: AuctionOutcome) {
    val highestBid = formatCad(auction.currentBid ?: auction.startingBid)
    val text = when (outcome) {
        // Not "Sold": in this app that word means Buy Now.
        AuctionOutcome.WonByHighestBid -> stringResource(R.string.outcome_won, highestBid)
        AuctionOutcome.ReserveNotMet -> stringResource(R.string.outcome_reserve_not_met, highestBid)
        AuctionOutcome.NoBids -> stringResource(R.string.outcome_no_bids)
        AuctionOutcome.BoughtWithBuyNow -> error("Shown by BoughtSummary")
    }
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = text, style = MaterialTheme.typography.titleMedium)
            BidCount(auction.bidCount)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpiredBadge()
            // "Reserve met" or "No reserve" says why the highest bid won; the other outcomes already say it.
            if (outcome == AuctionOutcome.WonByHighestBid) ReserveBadge(auction.reserveStatus)
        }
    }
}

/** Only the local buyer can use Buy Now, so a Sold lot is always one "you" bought. */
@Composable
private fun BoughtSummary(auction: AuctionPanelUiModel) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(R.string.outcome_bought),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        auction.buyNowPrice?.let { price ->
            Text(
                text = stringResource(R.string.outcome_bought_price, formatCad(price)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BidCount(bidCount: Int) {
    Text(
        text = if (bidCount == 0) {
            stringResource(R.string.vehicle_no_bids)
        } else {
            pluralStringResource(R.plurals.vehicle_bid_count, bidCount, bidCount)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Place bid stays visible but disabled once the auction ends; Buy Now shows only while it's usable (US-5). */
@Composable
private fun Actions(
    auction: AuctionPanelUiModel,
    onBidClick: () -> Unit,
    onBuyNowClick: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val buyNowPrice = auction.buyNowPrice
        if (auction.isOpen && buyNowPrice != null) {
            OutlinedButton(onClick = onBuyNowClick, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.buy_now_for, formatCad(buyNowPrice)))
            }
        }
        Button(onClick = onBidClick, enabled = auction.isOpen, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.place_bid))
        }
    }
}

internal fun previewPanel(
    currentBid: Long? = 21_000,
    bidCount: Int = 11,
    reserveStatus: ReserveStatus = ReserveStatus.NotMet,
    buyNowPrice: Long? = 30_000,
    outcome: AuctionOutcome? = null,
    endsIn: Duration = Duration.ofHours(27),
) = AuctionPanelUiModel(
    currentBid = currentBid,
    startingBid = 15_000,
    bidCount = bidCount,
    endsAt = PreviewNow + endsIn,
    reserveStatus = reserveStatus,
    buyNowPrice = buyNowPrice,
    outcome = outcome,
)

@Preview(showBackground = true)
@Composable
private fun AuctionPanelOpenPreview() {
    PreviewTheme { AuctionPanel(previewPanel(), onBidClick = {}, onBuyNowClick = {}) }
}

@Preview(showBackground = true)
@Composable
private fun AuctionPanelUrgentNoBuyNowPreview() {
    PreviewTheme {
        AuctionPanel(
            previewPanel(currentBid = null, bidCount = 0, buyNowPrice = null, endsIn = Duration.ofMinutes(8)),
            onBidClick = {},
            onBuyNowClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AuctionPanelWonPreview() {
    PreviewTheme {
        AuctionPanel(
            previewPanel(reserveStatus = ReserveStatus.Met, outcome = AuctionOutcome.WonByHighestBid),
            onBidClick = {},
            onBuyNowClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AuctionPanelReserveNotMetPreview() {
    PreviewTheme { AuctionPanel(previewPanel(outcome = AuctionOutcome.ReserveNotMet), onBidClick = {}, onBuyNowClick = {}) }
}

@Preview(showBackground = true)
@Composable
private fun AuctionPanelNoBidsPreview() {
    PreviewTheme {
        AuctionPanel(
            previewPanel(currentBid = null, bidCount = 0, outcome = AuctionOutcome.NoBids),
            onBidClick = {},
            onBuyNowClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AuctionPanelBoughtPreview() {
    PreviewTheme { AuctionPanel(previewPanel(outcome = AuctionOutcome.BoughtWithBuyNow), onBidClick = {}, onBuyNowClick = {}) }
}
