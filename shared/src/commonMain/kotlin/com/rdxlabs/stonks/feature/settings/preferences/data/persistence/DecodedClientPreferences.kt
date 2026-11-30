package com.rdxlabs.stonks.feature.settings.preferences.data.persistence

import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences

internal data class DecodedClientPreferences(
    val preferences: ClientPreferences,
    val migrated: Boolean,
)
