package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class PrivacyPreferencesPatch(
    val sendTypingIndicators: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val warnExternalLinks: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val displayEmbeds: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: PrivacyPreferences): PrivacyPreferences = value.copy(
        sendTypingIndicators = sendTypingIndicators.resolve(value.sendTypingIndicators),
        warnExternalLinks = warnExternalLinks.resolve(value.warnExternalLinks),
        displayEmbeds = displayEmbeds.resolve(value.displayEmbeds),
    )
}
