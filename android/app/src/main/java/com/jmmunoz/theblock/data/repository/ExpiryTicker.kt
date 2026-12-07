package com.jmmunoz.theblock.data.repository

import com.jmmunoz.theblock.core.clock.Clock
import java.time.Duration
import java.time.Instant
import kotlin.time.toKotlinDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Emits "now" immediately, then only when the next auction in [sortedEndTimes] ends (D4).
 * Completes after the last one: no per-second ticking.
 */
fun expiryTicks(sortedEndTimes: List<Instant>, clock: Clock): Flow<Instant> = flow {
    while (true) {
        val now = clock.now()
        emit(now)
        val next = sortedEndTimes.firstOrNull { it.isAfter(now) } ?: break
        // delay(Duration) rounds up to whole milliseconds, so it never wakes before `next`.
        delay(Duration.between(now, next).toKotlinDuration())
    }
}
