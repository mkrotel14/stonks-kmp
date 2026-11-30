package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageFlags(
    val rawBits: Long = 0,
) {
    public val suppressNotifications: Boolean get() = rawBits and SUPPRESS_NOTIFICATIONS != 0L
    public val mentionsEveryone: Boolean get() = rawBits and MENTIONS_EVERYONE != 0L
    public val mentionsOnline: Boolean get() = rawBits and MENTIONS_ONLINE != 0L

    public fun withSuppressNotifications(enabled: Boolean): MessageFlags = withBit(SUPPRESS_NOTIFICATIONS, enabled)
    public fun withMentionsEveryone(enabled: Boolean): MessageFlags =
        MessageFlags(if (enabled) (rawBits or MENTIONS_EVERYONE) and MENTIONS_ONLINE.inv() else rawBits and MENTIONS_EVERYONE.inv())

    public fun withMentionsOnline(enabled: Boolean): MessageFlags =
        MessageFlags(if (enabled) (rawBits or MENTIONS_ONLINE) and MENTIONS_EVERYONE.inv() else rawBits and MENTIONS_ONLINE.inv())

    private fun withBit(bit: Long, enabled: Boolean): MessageFlags =
        MessageFlags(if (enabled) rawBits or bit else rawBits and bit.inv())

    public companion object {
        public const val SUPPRESS_NOTIFICATIONS: Long = 1
        public const val MENTIONS_EVERYONE: Long = 2
        public const val MENTIONS_ONLINE: Long = 4
    }
}
