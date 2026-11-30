package com.rdxlabs.stonks.feature.community.domain.model

public data class CommunityInvite(
    val code: String,
    val serverId: String,
    val channelId: String,
    val creatorId: String,
    val maximumUses: Long?,
    val uses: Long,
    val expiresAt: String?,
)
