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
    fun `odometer is formatted with grouping and km`() {
        assertEquals("123,456 km", formatKm(123_456))
        assertEquals("0 km", formatKm(0))
    }
}
