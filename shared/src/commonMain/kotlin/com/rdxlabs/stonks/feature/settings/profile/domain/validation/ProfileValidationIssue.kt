package com.rdxlabs.stonks.feature.settings.profile.domain.validation

public data class ProfileValidationIssue(
    val field: String,
    val message: String,
)
