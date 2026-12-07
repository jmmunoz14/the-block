package com.jmmunoz.theblock.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.core.theme.TheBlockTheme
import java.time.Instant

/** A fixed "now" so previews render the same countdown every time. */
val PreviewNow: Instant = Instant.parse("2026-12-06T12:00:00Z")

/** Theme plus a frozen [LocalClock], for `@Preview`s only. */
@Composable
fun PreviewTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalClock provides Clock { PreviewNow }) {
        TheBlockTheme(content = content)
    }
}
