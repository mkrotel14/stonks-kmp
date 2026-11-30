package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface MessagingGatewayMutation {
    public val channelId: String

    public data class Created(val message: Message) : MessagingGatewayMutation {
        override val channelId: String get() = message.channelId
    }

    public data class Updated(
        override val channelId: String,
        val messageId: String,
        val patch: MessagePatch,
    ) : MessagingGatewayMutation

    public data class EmbedsAppended(
        override val channelId: String,
        val messageId: String,
        val embeds: List<MessageEmbed>,
    ) : MessagingGatewayMutation

    public data class Deleted(override val channelId: String, val messageId: String) : MessagingGatewayMutation
    public data class ReactionAdded(
        override val channelId: String,
        val messageId: String,
        val emoji: String,
        val userId: String,
    ) : MessagingGatewayMutation

    public data class ReactionRemoved(
        override val channelId: String,
        val messageId: String,
        val emoji: String,
        val userId: String,
    ) : MessagingGatewayMutation

    public data class ReactionRemovedAll(
        override val channelId: String,
        val messageId: String,
        val emoji: String,
    ) : MessagingGatewayMutation

    public data class ReactionsCleared(override val channelId: String, val messageId: String) : MessagingGatewayMutation
}
