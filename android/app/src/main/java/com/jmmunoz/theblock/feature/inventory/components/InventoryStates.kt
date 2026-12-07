package com.jmmunoz.theblock.feature.inventory.components

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.CenteredLoading
import com.jmmunoz.theblock.core.ui.CenteredMessage
import com.jmmunoz.theblock.core.ui.PreviewTheme

@Composable
fun InventoryLoading(modifier: Modifier = Modifier) {
    CenteredLoading(description = stringResource(R.string.inventory_loading), modifier = modifier)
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
