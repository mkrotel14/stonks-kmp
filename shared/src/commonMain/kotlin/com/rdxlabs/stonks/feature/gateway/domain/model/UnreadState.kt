package com.rdxlabs.stonks.feature.gateway.domain.model

public data class UnreadState(
    val id: UnreadId,
    val lastMessageId: String?,
    val mentionIds: List<String>,
)
