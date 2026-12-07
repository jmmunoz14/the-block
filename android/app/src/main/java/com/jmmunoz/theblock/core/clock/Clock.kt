package com.jmmunoz.theblock.core.clock

import java.time.Instant

/**
 * The app's only source of "now". Injected everywhere so tests can drive time
 * (see the test clock that follows the coroutine scheduler's virtual time).
 */
fun interface Clock {
    fun now(): Instant
}
