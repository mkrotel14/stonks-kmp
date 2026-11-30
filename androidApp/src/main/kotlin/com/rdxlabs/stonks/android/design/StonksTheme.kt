package com.rdxlabs.stonks.android.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StonksDarkScheme = darkColorScheme(
    primary = StonksColors.Accent,
    onPrimary = StonksColors.OnAccent,
    primaryContainer = StonksColors.AccentSoft,
    onPrimaryContainer = StonksColors.TextPrimary,
    secondary = StonksColors.TextSecondary,
    onSecondary = StonksColors.TextPrimary,
    background = StonksColors.Background,
    onBackground = StonksColors.TextPrimary,
    surface = StonksColors.Surface,
    onSurface = StonksColors.TextPrimary,
    surfaceVariant = StonksColors.SurfaceHigh,
    onSurfaceVariant = StonksColors.TextSecondary,
    surfaceContainerLowest = StonksColors.Background,
    surfaceContainerLow = StonksColors.Surface,
    surfaceContainer = StonksColors.SurfaceContainer,
    surfaceContainerHigh = StonksColors.SurfaceHigh,
    surfaceContainerHighest = StonksColors.SurfaceHighest,
    outline = StonksColors.TextMuted,
    outlineVariant = StonksColors.Divider,
    error = StonksColors.Danger,
    onError = StonksColors.OnAccent,
)

private val StonksLightScheme = lightColorScheme(
    primary = StonksColors.Accent,
    onPrimary = StonksColors.OnAccent,
    primaryContainer = Color(0xFFE4DEFF),
    onPrimaryContainer = Color(0xFF1B1145),
    secondary = Color(0xFF5A5E6A),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF1B1C21),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1C21),
    surfaceVariant = Color(0xFFE7E8EE),
    onSurfaceVariant = Color(0xFF5A5E6A),
    outline = Color(0xFF9CA0AB),
    error = StonksColors.DangerLight,
    onError = StonksColors.OnAccent,
)

@Composable
fun StonksTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Color = StonksColors.Accent,
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) {
        StonksDarkScheme.copy(
            primary = accent,
            primaryContainer = accent.copy(alpha = 0.18f),
        )
    } else {
        StonksLightScheme.copy(
            primary = accent,
            primaryContainer = accent.copy(alpha = 0.14f),
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        content = content,
    )
}
