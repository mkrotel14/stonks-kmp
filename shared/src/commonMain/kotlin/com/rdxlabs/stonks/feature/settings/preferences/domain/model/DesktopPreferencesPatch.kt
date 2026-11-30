package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class DesktopPreferencesPatch(
    val startWithComputer: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val startMinimized: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val minimizeToTray: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val spellcheck: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val developerMode: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val hardwareAcceleration: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: DesktopPreferences): DesktopPreferences = value.copy(
        startWithComputer = startWithComputer.resolve(value.startWithComputer),
        startMinimized = startMinimized.resolve(value.startMinimized),
        minimizeToTray = minimizeToTray.resolve(value.minimizeToTray),
        spellcheck = spellcheck.resolve(value.spellcheck),
        developerMode = developerMode.resolve(value.developerMode),
        hardwareAcceleration = hardwareAcceleration.resolve(value.hardwareAcceleration),
    )
}
