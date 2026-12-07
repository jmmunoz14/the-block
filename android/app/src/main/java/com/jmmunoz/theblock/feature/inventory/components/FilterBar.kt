package com.jmmunoz.theblock.feature.inventory.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.formatCad
import com.jmmunoz.theblock.core.format.formatCadCompact
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.feature.inventory.FilterOptions
import com.jmmunoz.theblock.feature.inventory.InventoryAction
import com.jmmunoz.theblock.feature.inventory.InventoryFilters
import com.jmmunoz.theblock.feature.inventory.InventorySort
import com.jmmunoz.theblock.feature.inventory.PricePreset

/** Search field + a row of filter chips. The screen places it outside the list, so it stays pinned. */
@Composable
fun InventoryFilterBar(
    searchText: String,
    filters: InventoryFilters,
    options: FilterOptions,
    onAction: (InventoryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPriceSheet by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    Column(modifier = modifier.fillMaxWidth()) {
        SearchField(
            text = searchText,
            onTextChange = { onAction(InventoryAction.QueryChanged(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SortChip(sort = filters.sort, onSelect = { onAction(InventoryAction.SortSelected(it)) })
            MenuFilterChip(
                name = stringResource(R.string.filter_make),
                selected = filters.make,
                options = options.makes,
                onSelect = { onAction(InventoryAction.MakeSelected(it)) },
            )
            MenuFilterChip(
                name = stringResource(R.string.filter_model),
                selected = filters.model,
                options = options.models,
                onSelect = { onAction(InventoryAction.ModelSelected(it)) },
                enabled = filters.make != null,
            )
            PriceChip(
                minPrice = filters.minPrice,
                maxPrice = filters.maxPrice,
                onOpen = {
                    // Otherwise focus returns to the search field when the sheet closes, and the keyboard pops up.
                    focusManager.clearFocus()
                    showPriceSheet = true
                },
                onClear = { onAction(InventoryAction.PriceRangeApplied(min = null, max = null)) },
            )
            MenuFilterChip(
                name = stringResource(R.string.filter_body_style),
                selected = filters.bodyStyle,
                options = options.bodyStyles,
                onSelect = { onAction(InventoryAction.BodyStyleSelected(it)) },
                optionLabel = ::bodyStyleLabel,
            )
            if (filters.isActive) {
                FilterChip(
                    selected = false,
                    onClick = { onAction(InventoryAction.ClearFilters) },
                    label = { Text(stringResource(R.string.filter_clear_all)) },
                )
            }
        }
    }

    if (showPriceSheet) {
        PriceRangeSheet(
            initialMin = filters.minPrice,
            initialMax = filters.maxPrice,
            onApply = { min, max -> onAction(InventoryAction.PriceRangeApplied(min, max)) },
            onDismiss = { showPriceSheet = false },
        )
    }
}

@Composable
private fun SearchField(text: String, onTextChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = modifier,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onTextChange("") }) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        singleLine = true,
        // Results update as the buyer types, so "search" only needs to put the keyboard away.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
    )
}

@Composable
private fun SortChip(sort: InventorySort, onSelect: (InventorySort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = false,
            onClick = { expanded = true },
            label = { Text(sortLabel(sort)) },
            trailingIcon = { DropDownIcon() },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            InventorySort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(sortLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** A chip that opens a menu of [options]; once something is selected it shows it, with a ✕ that clears it. */
@Composable
private fun MenuFilterChip(
    name: String,
    selected: String?,
    options: List<String>,
    onSelect: (String?) -> Unit,
    enabled: Boolean = true,
    optionLabel: (String) -> String = { it },
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { expanded = true },
            enabled = enabled,
            label = { Text(selected?.let(optionLabel) ?: name) },
            trailingIcon = {
                if (selected != null) ClearFilterIcon(filterName = name, onClear = { onSelect(null) }) else DropDownIcon()
            },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun PriceChip(minPrice: Long?, maxPrice: Long?, onOpen: () -> Unit, onClear: () -> Unit) {
    val name = stringResource(R.string.filter_price)
    val label = priceLabel(minPrice, maxPrice)
    FilterChip(
        selected = label != null,
        onClick = onOpen,
        label = { Text(label ?: name) },
        trailingIcon = { if (label != null) ClearFilterIcon(filterName = name, onClear = onClear) else DropDownIcon() },
    )
}

// Clicks on the icon don't reach the chip, so the ✕ clears in one tap and the chip itself still opens the menu.
@Composable
private fun ClearFilterIcon(filterName: String, onClear: () -> Unit) {
    Icon(
        painter = painterResource(R.drawable.ic_close),
        contentDescription = stringResource(R.string.filter_clear, filterName),
        modifier = Modifier
            .size(FilterChipDefaults.IconSize)
            .clickable(onClick = onClear),
    )
}

@Composable
private fun DropDownIcon() {
    Icon(
        painter = painterResource(R.drawable.ic_arrow_drop_down),
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}

@Composable
private fun sortLabel(sort: InventorySort): String = stringResource(
    when (sort) {
        InventorySort.EndingSoonest -> R.string.sort_ending_soonest
        InventorySort.PriceLowToHigh -> R.string.sort_price_low_high
        InventorySort.PriceHighToLow -> R.string.sort_price_high_low
        InventorySort.NewestYear -> R.string.sort_newest_year
    },
)

/** The dataset mixes "SUV" with lowercase "sedan"; capitalizing the first letter fixes both. */
private fun bodyStyleLabel(bodyStyle: String): String = bodyStyle.replaceFirstChar { it.titlecase() }

/** Null when no price filter is set. Presets keep their short labels; custom budgets show full amounts. */
@Composable
internal fun priceLabel(min: Long?, max: Long?): String? {
    if (min == null && max == null) return null
    PricePreset.matching(min, max)?.let { return presetLabel(it) }
    return when {
        min != null && max != null -> stringResource(R.string.price_between, formatCad(min), formatCad(max))
        min != null -> stringResource(R.string.price_from, formatCad(min))
        else -> stringResource(R.string.price_up_to, formatCad(checkNotNull(max)))
    }
}

/** Preset maxima end at $x,999, so the label names the next round amount: "$10k–$20k". */
@Composable
internal fun presetLabel(preset: PricePreset): String {
    val min = preset.min
    val max = preset.max
    return when {
        min == null -> stringResource(R.string.price_under, formatCadCompact(checkNotNull(max) + 1))
        max == null -> stringResource(R.string.price_and_up, formatCadCompact(min))
        else -> stringResource(R.string.price_between, formatCadCompact(min), formatCadCompact(max + 1))
    }
}

private val previewOptions = FilterOptions(
    makes = listOf("Honda", "Mazda", "Toyota"),
    models = listOf("CX-30", "CX-5"),
    bodyStyles = listOf("SUV", "sedan"),
)

@Preview(showBackground = true)
@Composable
private fun FilterBarIdlePreview() {
    PreviewTheme {
        InventoryFilterBar(searchText = "", filters = InventoryFilters(), options = previewOptions, onAction = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun FilterBarActivePreview() {
    PreviewTheme {
        InventoryFilterBar(
            searchText = "turbo",
            filters = InventoryFilters(
                query = "turbo",
                make = "Mazda",
                model = "CX-5",
                minPrice = PricePreset.From10kTo20k.min,
                maxPrice = PricePreset.From10kTo20k.max,
                sort = InventorySort.PriceLowToHigh,
            ),
            options = previewOptions,
            onAction = {},
        )
    }
}
