package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class AppearancePreferences(
    val theme: Theme = Theme.DARK,
    val accent: AccentColor = AccentColor("#777cc1"),
    val compactMode: Boolean = false,
    val reducedMotion: Boolean = false,
)
