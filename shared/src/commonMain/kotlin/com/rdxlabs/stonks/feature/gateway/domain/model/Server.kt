package com.rdxlabs.stonks.feature.gateway.domain.model

public data class Server(
    val id: String,
    val name: String,
    val description: String?,
    val icon: FileReference?,
    val banner: FileReference?,
    val ownerId: String,
    val channelIds: List<String>,
    val categories: List<Category>,
    val defaultPermissions: Long,
    val roles: Map<String, Role>,
)
