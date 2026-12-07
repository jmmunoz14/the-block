package com.jmmunoz.theblock.core.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the WCAG AA claim in D26: a palette tweak that breaks a pair fails here, not in review. */
class PaletteContrastTest {

    private val scheme = LightColorScheme
    private val auction = LightAuctionColors

    @Test
    fun `text on every brand and surface color meets AA for normal text`() {
        val textPairs = mapOf(
            "onPrimary on primary" to (scheme.onPrimary to scheme.primary),
            "onPrimaryContainer on primaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "onSecondary on secondary" to (scheme.onSecondary to scheme.secondary),
            "onSecondaryContainer on secondaryContainer" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "onBackground on background" to (scheme.onBackground to scheme.background),
            "onSurface on surface" to (scheme.onSurface to scheme.surface),
            "onSurfaceVariant on surface" to (scheme.onSurfaceVariant to scheme.surface),
            "onSurfaceVariant on background" to (scheme.onSurfaceVariant to scheme.background),
            "onSurfaceVariant on surfaceContainerHigh" to (scheme.onSurfaceVariant to scheme.surfaceContainerHigh),
            "onSurface on surfaceContainerHighest" to (scheme.onSurface to scheme.surfaceContainerHighest),
            "primary on surface" to (scheme.primary to scheme.surface),
            "primary on background" to (scheme.primary to scheme.background),
            "error on surface" to (scheme.error to scheme.surface),
            "onErrorContainer on errorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
            "inverseOnSurface on inverseSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
            "onStatus on success" to (auction.onStatus to auction.success),
            "onStatus on warning" to (auction.onStatus to auction.warning),
            "onStatus on expired" to (auction.onStatus to auction.expired),
        )
        textPairs.forEach { (name, pair) -> assertContrastAtLeast(4.5, name, pair.first, pair.second) }
    }

    @Test
    fun `outline meets the 3 to 1 minimum for field borders`() {
        assertContrastAtLeast(3.0, "outline on surface", scheme.outline, scheme.surface)
        assertContrastAtLeast(3.0, "outline on background", scheme.outline, scheme.background)
    }

    @Test
    fun `primary on its own container is below AA, which is why onPrimaryContainer is navy`() {
        assertTrue(contrast(scheme.primary, scheme.primaryContainer) < 4.5)
    }

    private fun assertContrastAtLeast(minimum: Double, name: String, foreground: Color, background: Color) {
        val ratio = contrast(foreground, background)
        assertTrue("$name is %.2f:1, needs %.1f:1".format(ratio, minimum), ratio >= minimum)
    }

    private fun contrast(a: Color, b: Color): Double {
        val lighter = maxOf(a.luminance(), b.luminance())
        val darker = minOf(a.luminance(), b.luminance())
        return (lighter + 0.05) / (darker + 0.05)
    }
}
