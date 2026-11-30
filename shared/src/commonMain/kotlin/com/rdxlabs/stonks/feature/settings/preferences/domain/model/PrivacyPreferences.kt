package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class PrivacyPreferences(
    val sendTypingIndicators: Boolean = true,
    val warnExternalLinks: Boolean = true,
    val displayEmbeds: Boolean = true,
)
