package com.rdxlabs.stonks.feature.messaging.domain.model

public data class SendMessageRequest(
    val channelId: String,
    val content: String? = null,
    val attachmentIds: List<String> = emptyList(),
    val replies: List<ReplyIntent> = emptyList(),
    val embeds: List<SendableEmbed> = emptyList(),
    val masquerade: MessageMasquerade? = null,
    val interactions: MessageInteractions? = null,
    val flags: MessageFlags = MessageFlags(),
    val idempotencyKey: String,
    val nonce: String? = null,
)
