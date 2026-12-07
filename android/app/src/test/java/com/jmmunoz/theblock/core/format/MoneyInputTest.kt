package com.jmmunoz.theblock.core.format

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyInputTest {

    @Test
    fun `plain digits parse as whole dollars`() {
        assertEquals(DollarInput.Amount(21_500), parseWholeDollars("21500"))
    }

    @Test
    fun `an empty field is Empty, not an error`() {
        assertEquals(DollarInput.Empty, parseWholeDollars(""))
    }

    @Test
    fun `a decimal amount is invalid instead of losing its point`() {
        // Stripping the "." would turn this into 2,150,000.
        assertEquals(DollarInput.Invalid, parseWholeDollars("21500.00"))
    }

    @Test
    fun `signs, separators, currency symbols and spaces are invalid`() {
        listOf("-500", "+500", "21,500", "$21500", " 21500", "21 500").forEach {
            assertEquals(it, DollarInput.Invalid, parseWholeDollars(it))
        }
    }

    @Test
    fun `more than seven digits is invalid instead of being cut short`() {
        assertEquals(DollarInput.Amount(9_999_999), parseWholeDollars("9999999"))
        assertEquals(DollarInput.Invalid, parseWholeDollars("21500000"))
    }

    @Test
    fun `digits from other scripts are invalid`() {
        assertEquals(DollarInput.Invalid, parseWholeDollars("٢١٥٠٠"))
    }
}
