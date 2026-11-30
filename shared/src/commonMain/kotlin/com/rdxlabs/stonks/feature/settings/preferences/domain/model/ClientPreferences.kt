package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class ClientPreferences(
    val appearance: AppearancePreferences = AppearancePreferences(),
    val notifications: NotificationPreferences = NotificationPreferences(),
    val privacy: PrivacyPreferences = PrivacyPreferences(),
    val localization: LocalizationPreferences = LocalizationPreferences(),
    val media: MediaPreferences = MediaPreferences(),
    val soundboard: SoundboardPreferences = SoundboardPreferences(),
    val desktop: DesktopPreferences = DesktopPreferences(),
    val keybinds: KeybindPreferences = KeybindPreferences(),
) {
    public companion object {
        public fun defaults(): ClientPreferences = ClientPreferences()
    }
}
