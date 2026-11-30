package com.rdxlabs.stonks.feature.gateway.domain.model

public data class ReconnectPolicy(
    val initialDelayMillis: Long = 1_000,
    val maximumDelayMillis: Long = 30_000,
) {
    public fun delayMillis(attempt: Int): Long {
        val exponent = (attempt - 1).coerceIn(0, 20)
        val multiplier = 1L shl exponent
        return (initialDelayMillis * multiplier).coerceAtMost(maximumDelayMillis)
    }
}
