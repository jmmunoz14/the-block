package com.jmmunoz.theblock.core.ui

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeLeftTest {

    private fun duration(days: Long = 0, hours: Long = 0, minutes: Long = 0, seconds: Long = 0, millis: Long = 0) =
        Duration.ofDays(days).plusHours(hours).plusMinutes(minutes).plusSeconds(seconds).plusMillis(millis)

    @Test
    fun `a day or more shows days and hours`() {
        assertEquals(TimeLeft("2d 4h", isUrgent = false), timeLeft(duration(days = 2, hours = 4, minutes = 30)))
    }

    @Test
    fun `an hour or more shows hours and minutes`() {
        assertEquals(TimeLeft("3h 12m", isUrgent = false), timeLeft(duration(hours = 3, minutes = 12)))
    }

    @Test
    fun `under an hour shows minutes and seconds in the urgent style`() {
        assertEquals(TimeLeft("08:41", isUrgent = true), timeLeft(duration(minutes = 8, seconds = 41)))
    }

    @Test
    fun `partial units round up`() {
        assertEquals("3h 12m", timeLeft(duration(hours = 3, minutes = 11, seconds = 1)).text)
        assertEquals("08:41", timeLeft(duration(minutes = 8, seconds = 40, millis = 1)).text)
        assertEquals("00:01", timeLeft(duration(millis = 400)).text)
    }

    @Test
    fun `exactly one hour is not urgent`() {
        assertEquals(TimeLeft("1h 0m", isUrgent = false), timeLeft(Duration.ofHours(1)))
    }

    @Test
    fun `one second under an hour is urgent`() {
        assertEquals(TimeLeft("59:59", isUrgent = true), timeLeft(duration(minutes = 59, seconds = 59)))
    }

    @Test
    fun `zero and negative time show 00_00`() {
        assertEquals("00:00", timeLeft(Duration.ZERO).text)
        assertEquals("00:00", timeLeft(Duration.ofSeconds(-5)).text)
    }

    @Test
    fun `under an hour the next tick is at the next whole second`() {
        assertEquals(Duration.ofMillis(300), nextTickIn(duration(minutes = 8, seconds = 41, millis = 300)))
        assertEquals(Duration.ofSeconds(1), nextTickIn(duration(minutes = 8, seconds = 41)))
        assertEquals(Duration.ofSeconds(1), nextTickIn(Duration.ofHours(1)))
    }

    @Test
    fun `over an hour the next tick is at the next whole minute`() {
        assertEquals(Duration.ofSeconds(30), nextTickIn(duration(hours = 3, minutes = 12, seconds = 30)))
        assertEquals(Duration.ofMinutes(1), nextTickIn(duration(hours = 3, minutes = 12)))
    }

    @Test
    fun `the text changes exactly at each tick`() {
        val remaining = duration(hours = 1, minutes = 0, seconds = 30)
        val afterTick = remaining - nextTickIn(remaining)
        assertEquals("1h 1m", timeLeft(remaining).text)
        assertEquals("1h 0m", timeLeft(afterTick).text)
        assertEquals("59:59", timeLeft(afterTick - nextTickIn(afterTick)).text)
    }

    @Test
    fun `no tick once the time is up`() {
        assertEquals(Duration.ZERO, nextTickIn(Duration.ZERO))
        assertEquals(Duration.ZERO, nextTickIn(Duration.ofSeconds(-1)))
    }
}
