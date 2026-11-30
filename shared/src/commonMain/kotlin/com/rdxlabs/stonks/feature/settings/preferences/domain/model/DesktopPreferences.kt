package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class DesktopPreferences(
    val startWithComputer: Boolean = false,
    val startMinimized: Boolean = false,
    val minimizeToTray: Boolean = true,
    val spellcheck: Boolean = true,
    val developerMode: Boolean = false,
    val hardwareAcceleration: Boolean = true,
)
