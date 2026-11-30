package com.rdxlabs.stonks.feature.gateway.domain.model

public data class Channel(
    val id: String,
    val type: String,
    val name: String?,
    val description: String?,
    val serverId: String?,
    val recipientIds: List<String>,
    val lastMessageId: String?,
    val ownerId: String?,
    val permissions: Long?,
    val defaultPermissions: PermissionOverride?,
    val rolePermissions: Map<String, PermissionOverride>,
    val slowmodeSeconds: Long?,
    val nsfw: Boolean,
    val voice: Boolean = false,
)
