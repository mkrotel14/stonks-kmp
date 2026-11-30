package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessagePatch(
    val content: MessageValueChange<String> = MessageValueChange.Unchanged,
    val editedAt: MessageValueChange<String> = MessageValueChange.Unchanged,
    val pinned: MessageValueChange<Boolean> = MessageValueChange.Unchanged,
    val reactions: MessageValueChange<List<MessageReaction>> = MessageValueChange.Unchanged,
    val embeds: MessageValueChange<List<MessageEmbed>> = MessageValueChange.Unchanged,
    val masquerade: MessageValueChange<MessageMasquerade> = MessageValueChange.Unchanged,
    val flags: MessageValueChange<MessageFlags> = MessageValueChange.Unchanged,
)
