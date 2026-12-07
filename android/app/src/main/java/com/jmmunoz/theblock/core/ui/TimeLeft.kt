package com.jmmunoz.theblock.core.ui

import java.time.Duration
import java.util.Locale

/** The countdown's text and whether it should look urgent (under an hour left). */
data class TimeLeft(val text: String, val isUrgent: Boolean)

private val ONE_SECOND: Duration = Duration.ofSeconds(1)
private val ONE_MINUTE: Duration = Duration.ofMinutes(1)
private val ONE_HOUR: Duration = Duration.ofHours(1)

/**
 * `2d 4h`, `3h 12m`, or `08:41` under an hour. Partial units round **up**, so the text reaches
 * `00:00` exactly at the end time, when the repository flips the lot to Expired (D18).
 */
fun timeLeft(remaining: Duration): TimeLeft {
    val clamped = remaining.coerceAtLeast(Duration.ZERO)
    val totalSeconds = clamped.ceilTo(ONE_SECOND).seconds
    if (totalSeconds < ONE_HOUR.seconds) {
        val text = String.format(Locale.ROOT, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
        return TimeLeft(text, isUrgent = true)
    }
    val totalMinutes = clamped.ceilTo(ONE_MINUTE).toMinutes()
    val days = totalMinutes / (24 * 60)
    val hours = totalMinutes % (24 * 60) / 60
    val minutes = totalMinutes % 60
    val text = if (days > 0) "${days}d ${hours}h" else "${hours}h ${minutes}m"
    return TimeLeft(text, isUrgent = false)
}

/**
 * How long until [timeLeft]'s text can next change: the next whole second under an hour,
 * the next whole minute above it (D18). Zero once the time is up.
 */
fun nextTickIn(remaining: Duration): Duration {
    if (remaining <= Duration.ZERO) return Duration.ZERO
    val unit = if (remaining <= ONE_HOUR) ONE_SECOND else ONE_MINUTE
    val untilBoundary = Duration.ofNanos(remaining.toNanos() % unit.toNanos())
    return if (untilBoundary.isZero) unit else untilBoundary
}

private fun Duration.ceilTo(unit: Duration): Duration {
    val units = (toNanos() + unit.toNanos() - 1) / unit.toNanos()
    return unit.multipliedBy(units)
}
