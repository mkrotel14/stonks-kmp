package com.rdxlabs.stonks.feature.gateway.domain.model

public data class ConnectionStatus(
    val phase: ConnectionPhase,
    val reason: ConnectionFailureReason? = null,
    val attempt: Int = 0,
)
