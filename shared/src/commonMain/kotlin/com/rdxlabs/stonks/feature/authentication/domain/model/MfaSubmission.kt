package com.rdxlabs.stonks.feature.authentication.domain.model

public data class MfaSubmission(
    val ticket: String,
    val method: MfaMethod,
    val code: String,
)
