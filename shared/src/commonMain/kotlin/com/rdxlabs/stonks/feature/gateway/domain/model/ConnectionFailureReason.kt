package com.rdxlabs.stonks.feature.gateway.domain.model

public enum class ConnectionFailureReason {
    AUTHENTICATION_FAILED,
    CONNECTION_LOST,
    SIGNED_OUT,
    INVALID_PAYLOAD,
}
