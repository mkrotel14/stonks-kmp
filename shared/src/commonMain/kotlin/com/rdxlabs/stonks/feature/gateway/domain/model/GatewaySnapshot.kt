package com.rdxlabs.stonks.feature.gateway.domain.model

public data class GatewaySnapshot(
    val currentUser: User,
    val users: Map<String, User>,
    val servers: Map<String, Server>,
    val channels: Map<String, Channel>,
    val members: Map<MemberId, Member>,
    val unreads: Map<UnreadId, UnreadState>,
    val voiceStates: Map<String, VoiceState>,
    val typingUsers: Map<String, Set<String>> = emptyMap(),
    val sequence: Long = 0,
    internal val directoryPresencePatches: Map<String, UserPatch> = emptyMap(),
) {
    /** Overlays live presence on a user from a REST member directory. */
    public fun withLivePresence(user: User): User {
        val live = if (user.id == currentUser.id) currentUser else users[user.id]
        if ((live?.relationship ?: user.relationship) == "BlockedOther") {
            return user.copy(online = false, autoAway = false)
        }
        if (live != null) return user.copy(online = live.online, status = live.status, autoAway = live.autoAway)
        val patch = directoryPresencePatches[user.id] ?: return user
        return user.copy(online = patch.online ?: user.online, autoAway = patch.autoAway ?: user.autoAway)
    }
}
