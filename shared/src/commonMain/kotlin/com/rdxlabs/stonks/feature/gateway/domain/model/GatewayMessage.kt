package com.rdxlabs.stonks.feature.gateway.domain.model

public data class GatewayMessage(
    val id: String,
    val channelId: String,
    val authorId: String?,
    val content: String?,
    val pinned: Boolean,
    val editedAt: String?,
)
