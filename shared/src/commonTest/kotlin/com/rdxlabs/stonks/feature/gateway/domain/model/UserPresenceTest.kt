package com.rdxlabs.stonks.feature.gateway.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class UserPresenceTest {
    private val user = User(
        id = "user-1",
        username = "alice",
        discriminator = null,
        displayName = null,
        pronouns = null,
        avatar = null,
        status = null,
        online = true,
        privileged = false,
        relationship = null,
        botOwnerId = null,
    )

    @Test
    fun autoAwayOnlyOverridesAbsentAndOnlineManualPresenceWhileConnected() {
        val cases = listOf(
            Triple(null, UserPresence.IDLE, UserPresence.ONLINE),
            Triple("Online", UserPresence.IDLE, UserPresence.ONLINE),
            Triple("Idle", UserPresence.IDLE, UserPresence.IDLE),
            Triple("Away", UserPresence.IDLE, UserPresence.IDLE),
            Triple("Focus", UserPresence.FOCUS, UserPresence.FOCUS),
            Triple("Busy", UserPresence.BUSY, UserPresence.BUSY),
            Triple("Invisible", UserPresence.OFFLINE, UserPresence.OFFLINE),
            Triple("Offline", UserPresence.OFFLINE, UserPresence.OFFLINE),
            Triple("FutureStatus", UserPresence.ONLINE, UserPresence.ONLINE),
        )

        for ((manual, withAutoAway, withoutAutoAway) in cases) {
            val online = user.copy(status = UserStatus("Status text", manual))
            val idle = online.copy(autoAway = true)
            assertEquals(withAutoAway, idle.effectivePresence, manual)
            assertEquals(withoutAutoAway, online.effectivePresence, manual)
            assertEquals(UserPresence.OFFLINE, idle.copy(online = false).effectivePresence, manual)
            assertEquals(online.status, idle.status)
            assertEquals(if (manual == null || manual == "Online") "Idle" else manual, idle.displayStatusPresence)
        }
        assertEquals(UserPresence.IDLE, user.copy(autoAway = true).effectivePresence)
        assertEquals(UserPresence.ONLINE, user.effectivePresence)
    }
}
