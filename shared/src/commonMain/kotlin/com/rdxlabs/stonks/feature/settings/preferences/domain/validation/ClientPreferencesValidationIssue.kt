package com.rdxlabs.stonks.feature.settings.preferences.domain.validation

public data class ClientPreferencesValidationIssue(
    val field: String,
    val message: String,
)
