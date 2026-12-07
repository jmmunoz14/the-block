package com.jmmunoz.theblock.core.format

/**
 * What a typed money field holds. Input is never cleaned up: stripping characters would turn a pasted
 * "21500.00" into 2,150,000, so anything that isn't plain whole dollars is [Invalid] and the field says so.
 */
sealed interface DollarInput {
    data object Empty : DollarInput

    data class Amount(val dollars: Long) : DollarInput

    /** Decimals, signs, separators, spaces, or more than [MAX_DOLLAR_DIGITS] digits. */
    data object Invalid : DollarInput
}

/** Up to $9,999,999: far above any lot, and always fits in a Long. */
const val MAX_DOLLAR_DIGITS = 7

fun parseWholeDollars(text: String): DollarInput = when {
    text.isEmpty() -> DollarInput.Empty
    // ASCII digits only: Char.isDigit would also accept other scripts' digits.
    text.length > MAX_DOLLAR_DIGITS || text.any { it !in '0'..'9' } -> DollarInput.Invalid
    else -> DollarInput.Amount(text.toLong())
}

val DollarInput.dollarsOrNull: Long? get() = (this as? DollarInput.Amount)?.dollars
