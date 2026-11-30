package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageInteractions(
    val reactionOptions: Set<String> = emptySet(),
    val restrictReactions: Boolean = false,
)
