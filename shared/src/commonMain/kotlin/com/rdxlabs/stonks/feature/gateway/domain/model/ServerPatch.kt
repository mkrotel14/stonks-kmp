package com.rdxlabs.stonks.feature.gateway.domain.model

public data class ServerPatch(
    val name: String? = null,
    val description: String? = null,
    val ownerId: String? = null,
    val channelIds: List<String>? = null,
    val categories: List<Category>? = null,
    val clearedFields: Set<String> = emptySet(),
)
