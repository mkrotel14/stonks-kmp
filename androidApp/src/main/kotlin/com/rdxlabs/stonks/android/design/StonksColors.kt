package com.rdxlabs.stonks.android.design

import androidx.compose.ui.graphics.Color

/**
 * Stonks brand palette, mirroring the desktop client's dark theme.
 * Product surfaces read these through [androidx.compose.material3.MaterialTheme]
 * color roles; use the raw values only for accents without a Material role
 * (presence dots, highlighted rows).
 */
object StonksColors {
    val Background = Color(0xFF121317)
    val Surface = Color(0xFF1A1C22)
    val SurfaceContainer = Color(0xFF1F2129)
    val SurfaceHigh = Color(0xFF262832)
    val SurfaceHighest = Color(0xFF30333F)

    val Accent = Color(0xFF7C5CFC)
    val AccentSoft = Color(0x2E7C5CFC)
    val OnAccent = Color(0xFFFFFFFF)

    val TextPrimary = Color(0xFFF2F3F5)
    val TextSecondary = Color(0xFFA7ABB6)
    val TextMuted = Color(0xFF6E727C)

    // Desktop design-system danger tokens (src/design/tokens.stylex.ts).
    val Danger = Color(0xFFFFB4AB)
    val DangerLight = Color(0xFFA6383E)
    val Online = Color(0xFF3BA55D)
    val Away = Color(0xFFF3CB8E)
    val Divider = Color(0x14FFFFFF)
}
