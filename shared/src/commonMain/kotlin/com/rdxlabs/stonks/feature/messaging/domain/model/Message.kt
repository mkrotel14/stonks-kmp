package com.rdxlabs.stonks.feature.messaging.domain.model

public data class Message(
    val id: String,
    val nonce: String? = null,
    val channelId: String,
    val author: MessageAuthor,
    val webhook: MessageWebhook? = null,
    val content: String? = null,
    val system: MessageSystemEvent? = null,
    val attachments: List<MessageAttachment> = emptyList(),
    val editedAt: String? = null,
    val embeds: List<MessageEmbed> = emptyList(),
    val mentionedUserIds: List<String> = emptyList(),
    val mentionedRoleIds: List<String> = emptyList(),
    val replyIds: List<String> = emptyList(),
    val reactions: List<MessageReaction> = emptyList(),
    val interactions: MessageInteractions = MessageInteractions(),
    val masquerade: MessageMasquerade? = null,
    val pinned: Boolean = false,
    val flags: MessageFlags = MessageFlags(),
)
