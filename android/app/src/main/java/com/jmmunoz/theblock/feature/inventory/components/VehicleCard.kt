package com.jmmunoz.theblock.feature.inventory.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.formatCad
import com.jmmunoz.theblock.core.format.formatKm
import com.jmmunoz.theblock.core.ui.AuctionCountdown
import com.jmmunoz.theblock.core.ui.ExpiredBadge
import com.jmmunoz.theblock.core.ui.PreviewNow
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.core.ui.ReserveBadge
import com.jmmunoz.theblock.core.ui.TitleStatusBadge
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.inventory.VehicleCardUiModel
import java.time.Duration

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehicleCard(
    card: VehicleCardUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // White on the off-white background, with a hairline border instead of a tint or shadow (D26).
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VehicleThumbnail(imageUrl = card.imageUrl)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.vehicle_odometer_location, formatKm(card.odometerKm), card.location),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PriceLine(card)
                TimeLine(card)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ReserveBadge(card.reserveStatus)
                    TitleStatusBadge(card.titleStatus)
                }
            }
        }
    }
}

@Composable
private fun VehicleThumbnail(imageUrl: String?) {
    val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)
    // A fixed size lets Coil decode at thumbnail size instead of the full 800x600 image.
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(imageUrl)
            .crossfade(true)
            .build(),
        contentDescription = null, // Decorative: the title next to it describes the vehicle.
        placeholder = placeholder,
        error = placeholder,
        fallback = placeholder,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(width = 112.dp, height = 84.dp)
            .clip(MaterialTheme.shapes.small),
    )
}

@Composable
private fun PriceLine(card: VehicleCardUiModel) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = card.currentBid?.let(::formatCad)
                ?: stringResource(R.string.vehicle_starting_at, formatCad(card.startingBid)),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = if (card.bidCount == 0) {
                stringResource(R.string.vehicle_no_bids)
            } else {
                pluralStringResource(R.plurals.vehicle_bid_count, card.bidCount, card.bidCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimeLine(card: VehicleCardUiModel) {
    if (card.isExpired) {
        ExpiredBadge()
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.vehicle_time_left),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Only this composable reads the ticking time, so the card itself never recomposes on a tick.
        AuctionCountdown(endsAt = card.endsAt)
    }
}

internal fun previewCard(
    id: String = "preview",
    currentBid: Long? = 21_000,
    bidCount: Int = 11,
    endsIn: Duration = Duration.ofHours(27),
    isExpired: Boolean = false,
    reserveStatus: ReserveStatus = ReserveStatus.NotMet,
    titleStatus: TitleStatus = TitleStatus.Clean,
) = VehicleCardUiModel(
    id = id,
    title = "2021 Toyota RAV4 XLE",
    imageUrl = null,
    odometerKm = 48_210,
    location = "Mississauga, Ontario",
    currentBid = currentBid,
    startingBid = 15_000,
    bidCount = bidCount,
    endsAt = PreviewNow + endsIn,
    isExpired = isExpired,
    reserveStatus = reserveStatus,
    titleStatus = titleStatus,
)

@Preview(showBackground = true)
@Composable
private fun VehicleCardOpenPreview() {
    PreviewTheme { VehicleCard(previewCard(), onClick = {}) }
}

@Preview(showBackground = true)
@Composable
private fun VehicleCardUrgentPreview() {
    PreviewTheme {
        VehicleCard(previewCard(endsIn = Duration.ofMinutes(8).plusSeconds(41), reserveStatus = ReserveStatus.Met), onClick = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun VehicleCardExpiredPreview() {
    PreviewTheme { VehicleCard(previewCard(isExpired = true, endsIn = Duration.ZERO), onClick = {}) }
}

@Preview(showBackground = true)
@Composable
private fun VehicleCardSalvageNoBidsPreview() {
    PreviewTheme {
        VehicleCard(
            previewCard(currentBid = null, bidCount = 0, reserveStatus = ReserveStatus.NoReserve, titleStatus = TitleStatus.Salvage),
            onClick = {},
        )
    }
}
