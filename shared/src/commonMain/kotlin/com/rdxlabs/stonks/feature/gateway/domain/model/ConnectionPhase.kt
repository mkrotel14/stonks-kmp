package com.rdxlabs.stonks.feature.gateway.domain.model

public enum class ConnectionPhase {
    IDLE,
    CONNECTING,
    AUTHENTICATED,
    READY,
    RECONNECTING,
    FAILED,
    LOGGED_OUT,
}
