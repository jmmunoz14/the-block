package com.jmmunoz.theblock.feature.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.format.formatGrade
import com.jmmunoz.theblock.core.format.formatKm
import com.jmmunoz.theblock.core.theme.auctionColors
import com.jmmunoz.theblock.core.ui.PreviewTheme
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.feature.detail.VehicleDetailUiModel
import java.util.Locale

/** Title, lot and VIN, with the title status right below where a buyer can't miss it. */
@Composable
fun DetailHeader(vehicle: VehicleDetailUiModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = vehicle.title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.detail_lot_vin, vehicle.lot, vehicle.vin),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TitleStatusBanner(vehicle.titleStatus)
    }
}

/**
 * Unlike the card's `TitleStatusBadge`, a clean title is shown too: on the detail screen the buyer
 * is deciding, so "Clean" is information, not noise.
 */
@Composable
fun TitleStatusBanner(status: TitleStatus, modifier: Modifier = Modifier) {
    val text = when (status) {
        TitleStatus.Clean -> R.string.title_clean
        TitleStatus.Rebuilt -> R.string.title_rebuilt
        TitleStatus.Salvage -> R.string.title_salvage
        TitleStatus.Unknown -> R.string.title_unverified
    }
    val isWarning = status != TitleStatus.Clean
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = if (isWarning) MaterialTheme.auctionColors.warning else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (isWarning) MaterialTheme.auctionColors.onStatus else MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = stringResource(text),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
fun SpecsSection(vehicle: VehicleDetailUiModel, modifier: Modifier = Modifier) {
    Section(title = stringResource(R.string.detail_specs), modifier = modifier) {
        SpecRow(R.string.spec_engine, vehicle.engine)
        SpecRow(R.string.spec_transmission, vehicle.transmission.capitalized())
        SpecRow(R.string.spec_drivetrain, vehicle.drivetrain)
        SpecRow(R.string.spec_fuel_type, vehicle.fuelType.capitalized())
        SpecRow(R.string.spec_odometer, formatKm(vehicle.odometerKm))
        SpecRow(R.string.spec_exterior_color, vehicle.exteriorColor)
        SpecRow(R.string.spec_interior_color, vehicle.interiorColor)
        SpecRow(R.string.spec_body_style, vehicle.bodyStyle)
    }
}

@Composable
private fun SpecRow(label: Int, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(label),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ConditionSection(vehicle: VehicleDetailUiModel, modifier: Modifier = Modifier) {
    Section(title = stringResource(R.string.detail_condition), modifier = modifier) {
        val grade = formatGrade(vehicle.conditionGrade)
        val description = stringResource(R.string.condition_grade_description, grade)
        // One node with a plain description, so TalkBack reads a grade rather than a progress value.
        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GradeBar(fraction = (vehicle.conditionGrade / MAX_GRADE).toFloat(), modifier = Modifier.weight(1f))
            Text(text = stringResource(R.string.condition_grade, grade), style = MaterialTheme.typography.titleMedium)
        }
        Text(text = vehicle.conditionReport, style = MaterialTheme.typography.bodyMedium)
    }
}

/** A plain drawn bar, not a progress indicator: a grade isn't progress. */
@Composable
private fun GradeBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
    }
}

@Composable
fun DamageSection(damageNotes: List<String>, modifier: Modifier = Modifier) {
    Section(title = stringResource(R.string.detail_damage), modifier = modifier) {
        if (damageNotes.isEmpty()) {
            Text(text = stringResource(R.string.damage_none), style = MaterialTheme.typography.bodyMedium)
        } else {
            damageNotes.forEach { note ->
                Text(text = "• $note", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun DealershipSection(vehicle: VehicleDetailUiModel, modifier: Modifier = Modifier) {
    Section(title = stringResource(R.string.detail_dealership), modifier = modifier) {
        Text(text = vehicle.dealership, style = MaterialTheme.typography.titleSmall)
        Text(
            text = vehicle.location,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Section(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

// The dataset has lower-case values such as "automatic" and "gasoline".
private fun String.capitalized(): String = replaceFirstChar { it.titlecase(Locale.CANADA) }

private const val MAX_GRADE = 5.0

internal fun previewVehicle(
    titleStatus: TitleStatus = TitleStatus.Clean,
    damageNotes: List<String> = emptyList(),
) = VehicleDetailUiModel(
    id = "preview",
    title = "2021 Toyota RAV4 XLE",
    lot = "A-0001",
    vin = "CG2UAF4T8LRBBVWJY",
    imageUrls = emptyList(),
    engine = "2.5L I4",
    transmission = "automatic",
    drivetrain = "AWD",
    fuelType = "gasoline",
    odometerKm = 48_210,
    exteriorColor = "Blue",
    interiorColor = "Light Grey",
    bodyStyle = "SUV",
    conditionGrade = 4.2,
    conditionReport = "Very clean vehicle inside and out.",
    damageNotes = damageNotes,
    titleStatus = titleStatus,
    dealership = "Highway 7 Auto Sales",
    location = "Mississauga, Ontario",
)

@Preview(showBackground = true)
@Composable
private fun DetailSectionsPreview() {
    val vehicle = previewVehicle(titleStatus = TitleStatus.Salvage, damageNotes = listOf("Scratch on rear bumper", "Chip in windshield"))
    PreviewTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            DetailHeader(vehicle)
            ConditionSection(vehicle)
            DamageSection(vehicle.damageNotes)
        }
    }
}
