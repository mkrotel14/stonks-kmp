package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessagePage(
    val messages: List<Message>,
    val hasMore: Boolean,
)
