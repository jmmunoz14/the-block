package com.jmmunoz.theblock.feature.detail.components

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
fun DetailLoading(modifier: Modifier = Modifier) {
    CenteredLoading(description = stringResource(R.string.detail_loading), modifier = modifier)
}

@Composable
fun DetailError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    CenteredMessage(message = stringResource(R.string.detail_error), modifier = modifier) {
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

/** [onBack] is null in a two-pane layout, where the list is still on screen. */
@Composable
fun DetailNotFound(onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    CenteredMessage(message = stringResource(R.string.detail_not_found), modifier = modifier) {
        if (onBack != null) {
            Button(onClick = onBack) { Text(stringResource(R.string.navigate_back)) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DetailErrorPreview() {
    PreviewTheme { DetailError(onRetry = {}) }
}

@Preview(showBackground = true)
@Composable
private fun DetailNotFoundPreview() {
    PreviewTheme { DetailNotFound(onBack = {}) }
}
