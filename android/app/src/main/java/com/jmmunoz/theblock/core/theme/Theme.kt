package com.jmmunoz.theblock.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = White,
    primaryContainer = BrandBlueContainer,
    // Navy, not blue: blue on the light-blue container is only 4.18:1.
    onPrimaryContainer = Navy,
    secondary = Navy,
    onSecondary = White,
    secondaryContainer = SurfaceContainerHigh,
    onSecondaryContainer = Ink,
    background = Background,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = SurfaceContainerHigh,
    onSurfaceVariant = InkVariant,
    surfaceContainerLowest = White,
    surfaceContainerLow = Background,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    surfaceContainerHighest = SurfaceContainerHighest,
    inverseSurface = Ink,
    inverseOnSurface = White,
    outline = Outline,
    outlineVariant = OutlineVariant,
    error = Error,
    onError = White,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

/** Auction states that Material has no role for. Each is used as a solid fill under white text. */
@Immutable
data class AuctionColors(
    val success: Color,
    val warning: Color,
    val expired: Color,
    val onStatus: Color,
)

internal val LightAuctionColors = AuctionColors(success = Success, warning = Warning, expired = Expired, onStatus = White)

private val LocalAuctionColors = staticCompositionLocalOf { LightAuctionColors }

val MaterialTheme.auctionColors: AuctionColors
    @Composable
    @ReadOnlyComposable
    get() = LocalAuctionColors.current

/** Light only, with dynamic color off, so the brand palette is always what the buyer sees (D26). */
@Composable
fun TheBlockTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAuctionColors provides LightAuctionColors) {
        MaterialTheme(
            colorScheme = LightColorScheme,
            typography = Typography,
            content = content,
        )
    }
}
