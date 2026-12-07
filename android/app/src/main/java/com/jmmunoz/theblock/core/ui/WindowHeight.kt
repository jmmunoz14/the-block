package com.jmmunoz.theblock.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/**
 * True when the window is shorter than Material's compact-height breakpoint (480 dp): a phone in
 * landscape, or a short split-screen pane. Reads the window, not the screen, so split-screen counts (D27).
 */
@Composable
fun isCompactHeight(): Boolean {
    val heightPx = LocalWindowInfo.current.containerSize.height
    // 0 means not measured yet (e.g. some previews): fall back to the portrait layout.
    return heightPx > 0 && with(LocalDensity.current) { heightPx.toDp() } < CompactHeightBreakpoint
}

private val CompactHeightBreakpoint = 480.dp
