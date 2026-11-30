package com.rdxlabs.stonks.feature.authentication.domain.model

public data class SessionCredential(
    val token: String,
    val sessionId: String,
)
