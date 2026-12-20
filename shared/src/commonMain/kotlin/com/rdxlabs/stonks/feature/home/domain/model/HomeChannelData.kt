package com.rdxlabs.stonks.feature.home.domain.model

public data class HomeChannelData(
    val id: String,
    val name: String,
    val serverId: String?,
    val isVoice: Boolean,
    val supportsMessaging: Boolean,
    val lastMessageId: String?,
    val mentionCount: Int,
)
