package com.rdxlabs.stonks.feature.settings.account.domain.validation

public data class AccountSecurityValidationIssue(
    val field: String,
    val message: String,
)
