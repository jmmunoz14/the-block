package com.jmmunoz.theblock.core.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus

/** A small label for a lot's status. Colors are theme roles only (D11). */
@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
fun ExpiredBadge(modifier: Modifier = Modifier) {
    StatusBadge(
        text = stringResource(R.string.status_expired),
        containerColor = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        modifier = modifier,
    )
}

@Composable
fun ReserveBadge(status: ReserveStatus, modifier: Modifier = Modifier) {
    val (text, container, content) = when (status) {
        ReserveStatus.NoReserve -> Triple(
            R.string.reserve_none,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        ReserveStatus.NotMet -> Triple(
            R.string.reserve_not_met,
            // Not surfaceVariant: that's the card's own color, so the badge would disappear into it.
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ReserveStatus.Met -> Triple(
            R.string.reserve_met,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
    StatusBadge(stringResource(text), container, content, modifier)
}

/** Nothing for a clean title; a warning style for anything a buyer should look at twice. */
@Composable
fun TitleStatusBadge(status: TitleStatus, modifier: Modifier = Modifier) {
    val text = when (status) {
        TitleStatus.Clean -> return
        TitleStatus.Rebuilt -> R.string.title_rebuilt
        TitleStatus.Salvage -> R.string.title_salvage
        TitleStatus.Unknown -> R.string.title_unverified
    }
    StatusBadge(
        text = stringResource(text),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier,
    )
}
