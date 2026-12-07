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

/** e.g. `123,456 km`. */
fun formatKm(km: Int): String = "${NumberFormat.getIntegerInstance(CANADA).format(km)} km"
