package com.jmmunoz.theblock.core.format

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun `money is formatted as whole Canadian dollars`() {
        assertEquals("$12,500", formatCad(12_500))
        assertEquals("$0", formatCad(0))
        assertEquals("$1,250,000", formatCad(1_250_000))
    }

    @Test
    fun `round thousands get a compact label and other amounts the full one`() {
        assertEquals("$10k", formatCadCompact(10_000))
        assertEquals("$35k", formatCadCompact(35_000))
        assertEquals("$9,999", formatCadCompact(9_999))
        assertEquals("$0", formatCadCompact(0))
    }

    @Test
    fun `odometer is formatted with grouping and km`() {
        assertEquals("123,456 km", formatKm(123_456))
        assertEquals("0 km", formatKm(0))
    }

    @Test
    fun `condition grade has exactly one decimal`() {
        assertEquals("4.2", formatGrade(4.2))
        assertEquals("4.0", formatGrade(4.0))
        assertEquals("1.5", formatGrade(1.5))
    }
}
