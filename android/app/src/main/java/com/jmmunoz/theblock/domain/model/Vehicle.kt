package com.jmmunoz.theblock.domain.model

/** The parts of a lot that never change during an auction. */
data class Vehicle(
    val id: String,
    val lot: String,
    val vin: String,
    val year: Int,
    val make: String,
    val model: String,
    val trim: String,
    val bodyStyle: String,
    val exteriorColor: String,
    val interiorColor: String,
    val engine: String,
    val transmission: String,
    val drivetrain: String,
    val fuelType: String,
    val odometerKm: Int,
    val conditionGrade: Double,
    val conditionReport: String,
    val damageNotes: List<String>,
    val titleStatus: TitleStatus,
    val city: String,
    val province: String,
    val sellingDealership: String,
    val imageUrls: List<String>,
) {
    /** "Year make model trim", skipping blank parts. Shared by the card and the detail screen. */
    val displayTitle: String
        get() = listOf(year.toString(), make, model, trim).filter { it.isNotBlank() }.joinToString(" ")
}

enum class TitleStatus {
    Clean,
    Rebuilt,
    Salvage,

    /** A value the app doesn't recognize; shown as "unverified" rather than failing the whole load. */
    Unknown,
}
