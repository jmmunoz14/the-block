package com.jmmunoz.theblock.core.format

import java.text.NumberFormat
import java.util.Locale

// A fixed Canadian locale: prices are CAD whatever the device language, so "$" never means USD.
private val CANADA = Locale.CANADA

/** Whole dollars as CAD with no cents, e.g. `$12,500`. The only place money is formatted. */
fun formatCad(amount: Long): String =
    NumberFormat.getCurrencyInstance(CANADA)
        .apply { maximumFractionDigits = 0 }
        .format(amount)

/** Short labels for round amounts, e.g. `$10k`; anything else falls back to [formatCad]. */
fun formatCadCompact(amount: Long): String =
    if (amount != 0L && amount % 1_000 == 0L) {
        "${NumberFormat.getCurrencyInstance(CANADA).currency?.getSymbol(CANADA)}${amount / 1_000}k"
    } else {
        formatCad(amount)
    }

/** e.g. `123,456 km`. */
fun formatKm(km: Int): String = "${NumberFormat.getIntegerInstance(CANADA).format(km)} km"

/** A condition grade with one decimal, e.g. `4.2`. A fixed locale, so it never renders as `4,2`. */
fun formatGrade(grade: Double): String = String.format(CANADA, "%.1f", grade)
