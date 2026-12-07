package com.jmmunoz.theblock.feature.inventory.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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

/**
 * Search field + a row of filter chips. The screen places it outside the list, so it stays pinned.
 * With [singleRow] (short windows, D27) the two share one row, so the bar doesn't eat half a landscape screen.
 */
@Composable
fun InventoryFilterBar(
    searchText: String,
    filters: InventoryFilters,
    options: FilterOptions,
    onAction: (InventoryAction) -> Unit,
    modifier: Modifier = Modifier,
    singleRow: Boolean = false,
) {
    var showPriceSheet by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val onOpenPriceSheet = {
        // Otherwise focus returns to the search field when the sheet closes, and the keyboard pops up.
        focusManager.clearFocus()
        showPriceSheet = true
    }
    val onQueryChange = { text: String -> onAction(InventoryAction.QueryChanged(text)) }

    if (singleRow) {
        Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                text = searchText,
                onTextChange = onQueryChange,
                modifier = Modifier
                    .width(SingleRowSearchWidth)
                    .padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            )
            FilterChips(
                filters = filters,
                options = options,
                onAction = onAction,
                onOpenPriceSheet = onOpenPriceSheet,
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            SearchField(
                text = searchText,
                onTextChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            FilterChips(
                filters = filters,
                options = options,
                onAction = onAction,
                onOpenPriceSheet = onOpenPriceSheet,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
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
private fun FilterChips(
    filters: InventoryFilters,
    options: FilterOptions,
    onAction: (InventoryAction) -> Unit,
    onOpenPriceSheet: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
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
            onOpen = onOpenPriceSheet,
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

@Composable
private fun SearchField(text: String, onTextChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = modifier,
        // One line, so a narrower field (landscape) keeps its single-line height instead of wrapping the hint.
        placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
            trailingIcon = { if (selected != null) ClearIcon() else DropDownIcon() },
        )
        if (selected != null) {
            ClearFilterTarget(filterName = name, onClear = { onSelect(null) }, modifier = Modifier.align(Alignment.CenterEnd))
        }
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
    Box {
        FilterChip(
            selected = label != null,
            onClick = onOpen,
            label = { Text(label ?: name) },
            trailingIcon = { if (label != null) ClearIcon() else DropDownIcon() },
        )
        if (label != null) {
            ClearFilterTarget(filterName = name, onClear = onClear, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}

/** Drawn inside the chip; the tap goes to [ClearFilterTarget] on top of it. */
@Composable
private fun ClearIcon() {
    Icon(
        painter = painterResource(R.drawable.ic_close),
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}

/**
 * A 48 dp target over the chip's ✕ (D28). The chip is only 32 dp tall, so a target inside it would
 * be 18 dp. Sitting on top as a sibling, it takes taps near the ✕ first, and the rest of the chip
 * still opens the menu. It's its own button for TalkBack ("Clear Make").
 */
@Composable
private fun ClearFilterTarget(filterName: String, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.filter_clear, filterName)
    Box(
        modifier = modifier
            // Centers the target on the ✕, which sits ClearIconCenterFromEnd in from the chip's end.
            .offset(x = MinTapTarget / 2 - ClearIconCenterFromEnd)
            .size(MinTapTarget)
            .clickable(
                interactionSource = null,
                indication = ripple(bounded = false, radius = MinTapTarget / 2),
                role = Role.Button,
                onClick = onClear,
            )
            .semantics { contentDescription = description },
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

private val MinTapTarget = 48.dp

// The chip's 8 dp end padding plus half of the 18 dp icon.
private val ClearIconCenterFromEnd = 8.dp + FilterChipDefaults.IconSize / 2

// Wide enough for the hint and a short query; the chips get the rest of the row.
private val SingleRowSearchWidth = 296.dp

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

@Preview(showBackground = true, widthDp = 800)
@Composable
private fun FilterBarSingleRowPreview() {
    PreviewTheme {
        InventoryFilterBar(
            searchText = "",
            filters = InventoryFilters(make = "Mazda"),
            options = previewOptions,
            onAction = {},
            singleRow = true,
        )
    }
}
