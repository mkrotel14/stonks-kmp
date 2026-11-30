package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageReaction(
    val emoji: String,
    val userIds: Set<String>,
)
