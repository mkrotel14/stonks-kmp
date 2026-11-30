package com.rdxlabs.stonks.feature.messaging.domain.model

public data class EditMessageRequest(
    val content: String? = null,
    val embeds: List<SendableEmbed>? = null,
)
