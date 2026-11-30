package com.rdxlabs.stonks.feature.authentication.domain.model

public data class MfaChallenge(
    val ticket: String,
    val allowedMethods: List<MfaMethod>,
)
