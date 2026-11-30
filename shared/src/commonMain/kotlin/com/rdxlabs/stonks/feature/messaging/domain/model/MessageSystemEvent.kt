package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface MessageSystemEvent {
    public data class Text(val content: String) : MessageSystemEvent
    public data class UserAdded(val userId: String, val byUserId: String) : MessageSystemEvent
    public data class UserRemoved(val userId: String, val byUserId: String) : MessageSystemEvent
    public data class UserJoined(val userId: String) : MessageSystemEvent
    public data class UserLeft(val userId: String) : MessageSystemEvent
    public data class UserKicked(val userId: String) : MessageSystemEvent
    public data class UserBanned(val userId: String) : MessageSystemEvent
    public data class ChannelRenamed(val name: String, val byUserId: String) : MessageSystemEvent
    public data class ChannelDescriptionChanged(val byUserId: String) : MessageSystemEvent
    public data class ChannelIconChanged(val byUserId: String) : MessageSystemEvent
    public data class ChannelOwnershipChanged(val fromUserId: String, val toUserId: String) : MessageSystemEvent
    public data class MessagePinned(val messageId: String, val byUserId: String) : MessageSystemEvent
    public data class MessageUnpinned(val messageId: String, val byUserId: String) : MessageSystemEvent
    public data class CallStarted(val byUserId: String, val finishedAt: String? = null) : MessageSystemEvent
    public data class Unknown(val type: String, val attributes: Map<String, String> = emptyMap()) : MessageSystemEvent
}
