package com.jmmunoz.theblock.core.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.jmmunoz.theblock.core.clock.Clock
import java.time.Duration
import java.time.Instant
import kotlin.time.toKotlinDuration
import kotlinx.coroutines.delay

/**
 * The injected [Clock], for composables that show time (D17). No default: a missing provider
 * should fail loudly rather than silently read the device clock.
 */
val LocalClock = staticCompositionLocalOf<Clock> { error("No Clock provided: wrap content in LocalClock") }

/**
 * Time left until [endsAt]. Owns its own ticking, so a tick recomposes only this text and never
 * the card or screen around it (D4). It's display only: Expired status comes from the repository.
 */
@Composable
fun AuctionCountdown(
    endsAt: Instant,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val clock = LocalClock.current
    val remaining by produceState(initialValue = clock.remainingUntil(endsAt), endsAt, clock) {
        while (value > Duration.ZERO) {
            delay(nextTickIn(value).toKotlinDuration())
            value = clock.remainingUntil(endsAt)
        }
    }
    val timeLeft = timeLeft(remaining)
    Text(
        text = timeLeft.text,
        modifier = modifier,
        style = style,
        color = if (timeLeft.isUrgent) MaterialTheme.colorScheme.error else LocalContentColor.current,
    )
}

private fun Clock.remainingUntil(endsAt: Instant): Duration =
    Duration.between(now(), endsAt).coerceAtLeast(Duration.ZERO)
