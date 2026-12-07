package com.jmmunoz.theblock.testing

import com.jmmunoz.theblock.core.clock.Clock
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler

/** Follows the scheduler's virtual time, so `advanceTimeBy` moves `delay()` and "now" together. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestClock(
    private val scheduler: TestCoroutineScheduler,
    private val origin: Instant = NOW,
) : Clock {
    override fun now(): Instant = origin.plusMillis(scheduler.currentTime)
}
