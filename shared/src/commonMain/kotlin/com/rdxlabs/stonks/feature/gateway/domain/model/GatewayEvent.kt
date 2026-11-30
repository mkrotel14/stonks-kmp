package com.rdxlabs.stonks.feature.gateway.domain.model

public sealed class GatewayEvent {
    public data class MessageCreated(val message: GatewayMessage) : GatewayEvent()
    public data class MessageUpdated(val messageId: String, val channelId: String) : GatewayEvent()
    public data class MessageDeleted(val messageId: String, val channelId: String) : GatewayEvent()
    public data class MessageAppended(val messageId: String, val channelId: String) : GatewayEvent()
    public data class ReactionAdded(
        val messageId: String,
        val channelId: String,
        val emojiId: String,
        val userId: String?
    ) : GatewayEvent()

    public data class ReactionRemoved(
        val messageId: String,
        val channelId: String,
        val emojiId: String,
        val userId: String?
    ) : GatewayEvent()

    public data class ReactionCleared(val messageId: String, val channelId: String, val emojiId: String) :
        GatewayEvent()

    public data class ChannelAcknowledged(val channelId: String, val userId: String, val messageId: String) :
        GatewayEvent()

    public data class TypingStarted(val channelId: String, val userId: String) : GatewayEvent()
    public data class TypingStopped(val channelId: String, val userId: String) : GatewayEvent()
    public data class ChannelCreated(val channel: Channel) : GatewayEvent()
    public data class ChannelUpdated(val channelId: String, val patch: ChannelPatch) : GatewayEvent()
    public data class ChannelDeleted(val channelId: String) : GatewayEvent()
    public data class GroupRecipientAdded(val channelId: String, val userId: String) : GatewayEvent()
    public data class GroupRecipientRemoved(val channelId: String, val userId: String) : GatewayEvent()
    public data class ServerCreated(val server: Server, val channels: List<Channel> = emptyList()) : GatewayEvent()
    public data class ServerUpdated(val serverId: String, val patch: ServerPatch) : GatewayEvent()
    public data class ServerDeleted(val serverId: String) : GatewayEvent()
    public data class RoleUpdated(val serverId: String, val role: Role) : GatewayEvent()
    public data class RoleDeleted(val serverId: String, val roleId: String) : GatewayEvent()
    public data class UserUpdated(val userId: String, val patch: UserPatch) : GatewayEvent()
    public data class MemberJoined(val user: User?, val member: Member) : GatewayEvent()
    public data class MemberUpdated(val memberId: MemberId, val patch: MemberPatch) : GatewayEvent()
    public data class MemberLeft(val serverId: String, val userId: String) : GatewayEvent()
    public data class UserPlatformWiped(val userId: String) : GatewayEvent()
    public data class VoiceChannelJoined(val channelId: String, val participant: VoiceParticipant) : GatewayEvent()
    public data class VoiceChannelLeft(val channelId: String, val userId: String) : GatewayEvent()
    public data class VoiceChannelMoved(
        val userId: String,
        val fromChannelId: String,
        val toChannelId: String,
        val participant: VoiceParticipant
    ) : GatewayEvent()

    public data class VoiceParticipantUpdated(val channelId: String, val patch: VoiceParticipantPatch) : GatewayEvent()
}
