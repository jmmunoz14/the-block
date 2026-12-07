package com.jmmunoz.theblock.feature.inventory.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.DollarInput
import com.jmmunoz.theblock.core.format.dollarsOrNull
import com.jmmunoz.theblock.core.format.parseWholeDollars
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.feature.inventory.PricePreset
import com.jmmunoz.theblock.feature.inventory.PriceRangeValidation
import com.jmmunoz.theblock.feature.inventory.validatePriceRange
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceRangeSheet(
    initialMin: Long?,
    initialMax: Long?,
    onApply: (min: Long?, max: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        PriceRangeContent(
            initialMin = initialMin,
            initialMax = initialMax,
            onApply = { min, max ->
                onApply(min, max)
                // Animate the sheet away before removing it.
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            },
        )
    }
}

/**
 * Preset budgets plus optional custom bounds. The typed values are a local draft until Apply,
 * because a half-typed budget isn't a filter yet (D21).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PriceRangeContent(
    initialMin: Long?,
    initialMax: Long?,
    onApply: (min: Long?, max: Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var minText by rememberSaveable { mutableStateOf(initialMin?.toString().orEmpty()) }
    var maxText by rememberSaveable { mutableStateOf(initialMax?.toString().orEmpty()) }
    val minInput = parseWholeDollars(minText)
    val maxInput = parseWholeDollars(maxText)
    val min = minInput.dollarsOrNull
    val max = maxInput.dollarsOrNull
    val minInvalid = minInput == DollarInput.Invalid
    val maxInvalid = maxInput == DollarInput.Invalid
    val rangeInvalid = validatePriceRange(min, max) != PriceRangeValidation.Valid
    val isValid = !minInvalid && !maxInvalid && !rangeInvalid
    val selectedPreset = PricePreset.matching(min, max)

    // Scrolls so a landscape phone with the keyboard open can still reach the button (D27).
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.price_sheet_title), style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PricePreset.entries.forEach { preset ->
                FilterChip(
                    selected = preset == selectedPreset,
                    onClick = {
                        minText = preset.min?.toString().orEmpty()
                        maxText = preset.max?.toString().orEmpty()
                    },
                    label = { Text(presetLabel(preset)) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PriceField(
                value = minText,
                onValueChange = { minText = it },
                label = stringResource(R.string.price_min),
                isError = minInvalid || rangeInvalid,
                modifier = Modifier.weight(1f),
            )
            PriceField(
                value = maxText,
                onValueChange = { maxText = it },
                label = stringResource(R.string.price_max),
                isError = maxInvalid || rangeInvalid,
                modifier = Modifier.weight(1f),
            )
        }
        if (!isValid) {
            Text(
                text = stringResource(
                    if (minInvalid || maxInvalid) R.string.amount_error_whole_dollars else R.string.price_min_above_max,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(
            modifier = Modifier.align(Alignment.End),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(
                onClick = {
                    minText = ""
                    maxText = ""
                },
            ) { Text(stringResource(R.string.price_reset)) }
            Button(onClick = { onApply(min, max) }, enabled = isValid) {
                Text(stringResource(R.string.price_apply))
            }
        }
    }
}

@Composable
private fun PriceField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        // Kept as typed: parseWholeDollars flags anything that isn't whole dollars instead of rewriting it.
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun PriceRangePresetPreview() {
    PreviewTheme { PriceRangeContent(initialMin = 10_000, initialMax = 19_999, onApply = { _, _ -> }) }
}

@Preview(showBackground = true)
@Composable
private fun PriceRangeErrorPreview() {
    PreviewTheme { PriceRangeContent(initialMin = 30_000, initialMax = 20_000, onApply = { _, _ -> }) }
}
