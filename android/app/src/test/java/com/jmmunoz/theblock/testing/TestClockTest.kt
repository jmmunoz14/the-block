package com.jmmunoz.theblock.testing

import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TestClockTest {

    @Test
    fun `advancing virtual time moves now by the same amount`() = runTest {
        val clock = TestClock(testScheduler)

        advanceTimeBy(1_500)

        assertEquals(NOW.plusMillis(1_500), clock.now())
    }

    @Test
    fun `now after a delay reflects the delayed time`() = runTest {
        val clock = TestClock(testScheduler)
        var observed: Instant? = null

        launch {
            delay(60_000)
            observed = clock.now()
        }
        advanceUntilIdle()

        assertEquals(NOW.plusSeconds(60), observed)
    }
}
