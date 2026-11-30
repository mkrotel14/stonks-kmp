package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class ClientPreferencesPatch(
    val appearance: AppearancePreferencesPatch? = null,
    val notifications: NotificationPreferencesPatch? = null,
    val privacy: PrivacyPreferencesPatch? = null,
    val localization: LocalizationPreferencesPatch? = null,
    val media: MediaPreferencesPatch? = null,
    val soundboard: SoundboardPreferencesPatch? = null,
    val desktop: DesktopPreferencesPatch? = null,
    val keybinds: KeybindPreferencesPatch? = null,
) {
    public fun applyTo(current: ClientPreferences): ClientPreferences = current.copy(
        appearance = appearance?.applyTo(current.appearance) ?: current.appearance,
        notifications = notifications?.applyTo(current.notifications) ?: current.notifications,
        privacy = privacy?.applyTo(current.privacy) ?: current.privacy,
        localization = localization?.applyTo(current.localization) ?: current.localization,
        media = media?.applyTo(current.media) ?: current.media,
        soundboard = soundboard?.applyTo(current.soundboard) ?: current.soundboard,
        desktop = desktop?.applyTo(current.desktop) ?: current.desktop,
        keybinds = keybinds?.applyTo(current.keybinds) ?: current.keybinds,
    )
}
