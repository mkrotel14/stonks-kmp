package com.rdxlabs.stonks.feature.gateway.domain.model

public data class ChannelPatch(
    val name: String? = null,
    val description: String? = null,
    val lastMessageId: String? = null,
    val ownerId: String? = null,
    val nsfw: Boolean? = null,
    val defaultPermissions: PermissionOverride? = null,
    val rolePermissions: Map<String, PermissionOverride>? = null,
    val clearedFields: Set<String> = emptySet(),
)
