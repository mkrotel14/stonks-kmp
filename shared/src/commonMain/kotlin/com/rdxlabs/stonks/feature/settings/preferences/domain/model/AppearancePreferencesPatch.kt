package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class AppearancePreferencesPatch(
    val theme: PreferenceUpdate<Theme> = PreferenceUpdate.Keep,
    val accent: PreferenceUpdate<AccentColor> = PreferenceUpdate.Keep,
    val compactMode: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val reducedMotion: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: AppearancePreferences): AppearancePreferences = value.copy(
        theme = theme.resolve(value.theme),
        accent = accent.resolve(value.accent),
        compactMode = compactMode.resolve(value.compactMode),
        reducedMotion = reducedMotion.resolve(value.reducedMotion),
    )
}
