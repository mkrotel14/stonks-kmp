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
)
