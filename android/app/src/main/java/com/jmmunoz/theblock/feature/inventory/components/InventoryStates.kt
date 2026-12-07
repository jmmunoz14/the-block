package com.jmmunoz.theblock.feature.inventory.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.PreviewTheme

@Composable
fun InventoryLoading(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.inventory_loading)
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
    }
}

@Composable
fun InventoryError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    CenteredMessage(message = stringResource(R.string.inventory_error), modifier = modifier) {
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
fun InventoryEmpty(modifier: Modifier = Modifier) {
    CenteredMessage(message = stringResource(R.string.inventory_empty), modifier = modifier)
}

/** Lots are listed, but none match: the way out is one tap away. */
@Composable
fun InventoryNoMatches(onClearFilters: () -> Unit, modifier: Modifier = Modifier) {
    CenteredMessage(message = stringResource(R.string.inventory_no_matches), modifier = modifier) {
        Button(onClick = onClearFilters) { Text(stringResource(R.string.clear_filters)) }
    }
}

@Composable
private fun CenteredMessage(
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        action()
    }
}

@Preview(showBackground = true)
@Composable
private fun InventoryErrorPreview() {
    PreviewTheme { InventoryError(onRetry = {}) }
}

@Preview(showBackground = true)
@Composable
private fun InventoryEmptyPreview() {
    PreviewTheme { InventoryEmpty() }
}

@Preview(showBackground = true)
@Composable
private fun InventoryNoMatchesPreview() {
    PreviewTheme { InventoryNoMatches(onClearFilters = {}) }
}
