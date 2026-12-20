package com.rdxlabs.stonks.feature.gateway.domain.model

public data class User(
    val id: String,
    val username: String,
    val discriminator: String?,
    val displayName: String?,
    val pronouns: String?,
    val avatar: FileReference?,
    val status: UserStatus?,
    val online: Boolean,
    val privileged: Boolean,
    val relationship: String?,
    val botOwnerId: String?,
    val autoAway: Boolean = false,
) {
    /** Status presence for display only. [status] retains the user's manual choice. */
    public val displayStatusPresence: String?
        get() {
            val manual = status?.presence
            return if (online && autoAway && (manual == null || manual.equals("Online", ignoreCase = true))) {
                "Idle"
            } else {
                manual
            }
        }

    public val effectivePresence: UserPresence
        get() = if (!online) UserPresence.OFFLINE else when (displayStatusPresence?.lowercase()) {
            "idle", "away" -> UserPresence.IDLE
            "focus" -> UserPresence.FOCUS
            "busy" -> UserPresence.BUSY
            "invisible", "offline" -> UserPresence.OFFLINE
            else -> UserPresence.ONLINE
        }
}
