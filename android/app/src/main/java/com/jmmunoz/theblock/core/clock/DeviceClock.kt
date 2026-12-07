package com.jmmunoz.theblock.core.clock

import java.time.Instant

object DeviceClock : Clock {
    override fun now(): Instant = Instant.now()
}
