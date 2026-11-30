package com.rdxlabs.stonks.feature.gateway.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReconnectPolicyTest {
    @Test
    fun doublesFromTheInitialDelayAndCapsAtTheMaximum() {
        val policy = ReconnectPolicy(initialDelayMillis = 250, maximumDelayMillis = 2_000)

        assertEquals(250L, policy.delayMillis(1))
        assertEquals(500L, policy.delayMillis(2))
        assertEquals(1_000L, policy.delayMillis(3))
        assertEquals(2_000L, policy.delayMillis(4))
        assertEquals(2_000L, policy.delayMillis(5))
        assertEquals(2_000L, policy.delayMillis(Int.MAX_VALUE))
    }

    @Test
    fun nonPositiveAttemptsUseTheInitialBoundedDelay() {
        val policy = ReconnectPolicy(initialDelayMillis = 1_000, maximumDelayMillis = 500)

        assertEquals(500L, policy.delayMillis(Int.MIN_VALUE))
        assertEquals(500L, policy.delayMillis(0))
        assertEquals(500L, policy.delayMillis(1))
    }

    @Test
    fun defaultBackoffIsAlwaysBounded() {
        val policy = ReconnectPolicy()

        (-2..100).forEach { attempt ->
            assertTrue(policy.delayMillis(attempt) in 1_000L..30_000L, "attempt $attempt")
        }
        assertEquals(1_000L, policy.delayMillis(1))
        assertEquals(16_000L, policy.delayMillis(5))
        assertEquals(30_000L, policy.delayMillis(6))
    }
}
