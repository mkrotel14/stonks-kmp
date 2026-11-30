package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageDraftKey(
    val deploymentUrl: String,
    val userId: String,
    val channelId: String,
)
