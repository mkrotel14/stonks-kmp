package com.rdxlabs.stonks.feature.gateway.data.protocol

import com.rdxlabs.stonks.feature.gateway.data.dto.*
import com.rdxlabs.stonks.feature.gateway.data.mapper.GatewayModelMapper
import com.rdxlabs.stonks.feature.gateway.domain.model.*
import com.rdxlabs.stonks.feature.messaging.data.gateway.GatewayMessagingPayloadDecoder
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*

internal class GatewayProtocolDecoder(
    private val json: Json,
) {
    private val messagingDecoder = GatewayMessagingPayloadDecoder(json)
    fun decode(text: String): List<GatewayProtocolMessage> {
        if (text.encodeToByteArray().size > GatewayPayloadPolicy.MAX_BYTES) {
            return listOf(GatewayProtocolMessage.InvalidPayload(null))
        }
        val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: return listOf(GatewayProtocolMessage.InvalidPayload(null))
        val messageType = root.string("type")
        if (!GatewayPayloadPolicy.isSafe(root)) {
            return listOf(GatewayProtocolMessage.InvalidPayload(messageType))
        }
        return when (messageType) {
            "Authenticated" -> listOf(GatewayProtocolMessage.Authenticated)
            "Ready" -> listOf(
                decodeDto<ReadyPayloadDto>(root)?.let(GatewayProtocolMessage::Ready)
                    ?: GatewayProtocolMessage.InvalidPayload(messageType),
            )

            "Error" -> listOf(GatewayProtocolMessage.AuthenticationError(root.string("error")))
            "Logout" -> listOf(GatewayProtocolMessage.LoggedOut)
            "Pong" -> listOf(GatewayProtocolMessage.Pong)
            "Bulk" -> root.array("v")?.flatMap { child ->
                (child as? JsonObject)?.let { decode(json.encodeToString(JsonObject.serializer(), it)) }
                    ?: listOf(GatewayProtocolMessage.InvalidPayload("Bulk"))
            } ?: listOf(GatewayProtocolMessage.InvalidPayload(messageType))

            in EVENT_TYPES -> {
                val event = decodeEvent(root)
                    ?: return listOf(GatewayProtocolMessage.InvalidPayload(messageType))
                buildList {
                    add(GatewayProtocolMessage.Event(event))
                    if (messageType in MESSAGE_EVENT_TYPES) {
                        val mutation = messagingDecoder.decode(root)
                        when {
                            mutation != null -> add(GatewayProtocolMessage.MessagingMutation(mutation))
                            !isIgnorableMessageAppend(messageType, root) -> {
                                add(GatewayProtocolMessage.InvalidPayload(messageType))
                            }
                        }
                    }
                }
            }

            else -> emptyList()
        }
    }

    private fun isIgnorableMessageAppend(messageType: String?, value: JsonObject): Boolean =
        messageType == "MessageAppend" &&
                ((value["append"] as? JsonObject)?.containsKey("embeds") != true)

    private fun decodeEvent(value: JsonObject): GatewayEvent? {
        return when (value.string("type")) {
            "Message" -> GatewayEvent.MessageCreated(
                GatewayMessage(
                    id = value.requiredString("_id") ?: return null,
                    channelId = value.requiredString("channel") ?: return null,
                    authorId = value.string("author"),
                    content = value.string("content"),
                    pinned = value.boolean("pinned") ?: false,
                    editedAt = value.string("edited"),
                ),
            )

            "MessageUpdate" -> GatewayEvent.MessageUpdated(
                value.id() ?: return null,
                value.requiredString("channel") ?: return null
            )

            "MessageDelete" -> GatewayEvent.MessageDeleted(
                value.id() ?: return null,
                value.requiredString("channel") ?: return null
            )

            "MessageAppend" -> GatewayEvent.MessageAppended(
                value.id() ?: return null,
                value.requiredString("channel") ?: return null
            )

            "MessageReact" -> reaction(value, true)
            "MessageUnreact" -> reaction(value, false)
            "MessageRemoveReaction" -> GatewayEvent.ReactionCleared(
                value.id() ?: return null,
                value.channelId() ?: return null,
                value.emojiId() ?: return null
            )

            "ChannelAck" -> GatewayEvent.ChannelAcknowledged(
                value.id() ?: return null,
                value.requiredString("user") ?: return null,
                value.string("message_id", "messageId") ?: return null
            )

            "ChannelStartTyping" -> GatewayEvent.TypingStarted(
                value.id() ?: return null,
                value.requiredString("user") ?: return null
            )

            "ChannelStopTyping" -> GatewayEvent.TypingStopped(
                value.id() ?: return null,
                value.requiredString("user") ?: return null
            )

            "ChannelCreate" -> decodeDto<ChannelDto>(value)?.let(GatewayModelMapper::channel)
                ?.let(GatewayEvent::ChannelCreated)

            "ChannelUpdate" -> GatewayEvent.ChannelUpdated(value.id() ?: return null, channelPatch(value))
            "ChannelDelete" -> GatewayEvent.ChannelDeleted(value.id() ?: return null)
            "ChannelGroupJoin" -> GatewayEvent.GroupRecipientAdded(
                value.id() ?: return null,
                value.requiredString("user") ?: return null
            )

            "ChannelGroupLeave" -> GatewayEvent.GroupRecipientRemoved(
                value.id() ?: return null,
                value.requiredString("user") ?: return null
            )

            "ServerCreate" -> value.objectValue("server")?.let { decodeDto<ServerDto>(it) }
                ?.let(GatewayModelMapper::server)
                ?.let { server ->
                    val channels = value.array("channels").orEmpty().mapNotNull { child ->
                        (child as? JsonObject)?.let { decodeDto<ChannelDto>(it) }
                            ?.let(GatewayModelMapper::channel)
                    }
                    GatewayEvent.ServerCreated(server, channels)
                }

            "ServerUpdate" -> GatewayEvent.ServerUpdated(value.id() ?: return null, serverPatch(value))
            "ServerDelete" -> GatewayEvent.ServerDeleted(value.id() ?: return null)
            "ServerRoleUpdate" -> roleUpdated(value)
            "ServerRoleDelete" -> GatewayEvent.RoleDeleted(
                value.id() ?: return null,
                value.string("role_id", "roleId") ?: return null
            )

            "UserUpdate" -> GatewayEvent.UserUpdated(value.id() ?: return null, userPatch(value))
            "ServerMemberJoin" -> memberJoined(value)
            "ServerMemberUpdate" -> memberUpdated(value)
            "ServerMemberLeave" -> GatewayEvent.MemberLeft(
                value.id() ?: return null,
                value.requiredString("user") ?: return null
            )

            "UserPlatformWipe" -> GatewayEvent.UserPlatformWiped(value.string("user_id", "userId") ?: return null)
            "VoiceChannelJoin" -> voiceJoined(value)
            "VoiceChannelLeave" -> GatewayEvent.VoiceChannelLeft(
                value.id() ?: return null,
                value.requiredString("user") ?: return null
            )

            "VoiceChannelMove" -> voiceMoved(value)
            "UserVoiceStateUpdate" -> voiceUpdated(value)
            else -> null
        }
    }

    private fun reaction(value: JsonObject, added: Boolean): GatewayEvent? {
        val id = value.id() ?: return null
        val channel = value.channelId() ?: return null
        val emoji = value.emojiId() ?: return null
        val user = value.string("user", "user_id", "userId")
        return if (added) GatewayEvent.ReactionAdded(id, channel, emoji, user) else GatewayEvent.ReactionRemoved(
            id,
            channel,
            emoji,
            user
        )
    }

    private fun roleUpdated(value: JsonObject): GatewayEvent? {
        val serverId = value.id() ?: return null
        val roleId = value.string("role_id", "roleId") ?: return null
        val data = value.objectValue("data") ?: return null
        val role = decodeDto<RoleDto>(data)?.let { GatewayModelMapper.role(roleId, it) } ?: return null
        return GatewayEvent.RoleUpdated(serverId, role)
    }

    private fun memberJoined(value: JsonObject): GatewayEvent? {
        val serverId = value.id() ?: return null
        val userElement = value["user"]
        val user = (userElement as? JsonObject)?.let { decodeDto<UserDto>(it)?.let(GatewayModelMapper::user) }
        val userId = user?.id ?: (userElement as? JsonPrimitive)?.contentOrNull ?: return null
        val memberData = value.objectValue("member") ?: return null
        val withId =
            JsonObject(memberData + ("_id" to buildJsonObject { put("server", serverId); put("user", userId) }))
        val member = decodeDto<MemberDto>(withId)?.let(GatewayModelMapper::member) ?: return null
        return GatewayEvent.MemberJoined(user, member)
    }

    private fun memberUpdated(value: JsonObject): GatewayEvent? {
        val id = value.objectValue("id") ?: return null
        val memberId = MemberId(id.string("server") ?: return null, id.string("user") ?: return null)
        return GatewayEvent.MemberUpdated(memberId, memberPatch(value))
    }

    private fun voiceJoined(value: JsonObject): GatewayEvent? {
        val channelId = value.id() ?: return null
        // The backend sends the joining user's single UserVoiceState (id is
        // the user id), not a channel-level state with a participants list.
        val state = value.objectValue("state") ?: return null
        return decodeDto<VoiceParticipantDto>(state)?.let(GatewayModelMapper::voiceParticipant)
            ?.let { GatewayEvent.VoiceChannelJoined(channelId, it) }
    }

    private fun voiceMoved(value: JsonObject): GatewayEvent? {
        val user = value.string("user") ?: return null
        val from = value.string("from") ?: return null
        val to = value.string("to") ?: return null
        val state = value.objectValue("state") ?: return null
        val participant = decodeDto<VoiceParticipantDto>(JsonObject(state + ("id" to JsonPrimitive(user))))
            ?.let(GatewayModelMapper::voiceParticipant) ?: return null
        return GatewayEvent.VoiceChannelMoved(user, from, to, participant)
    }

    private fun voiceUpdated(value: JsonObject): GatewayEvent? {
        val user = value.id() ?: return null
        val channel = value.string("channel_id", "channelId") ?: return null
        val data = value.objectValue("data") ?: return null
        val patch = decodeDto<VoiceParticipantPatchDto>(JsonObject(data + ("id" to JsonPrimitive(user))))
            ?.let(GatewayModelMapper::voiceParticipantPatch) ?: return null
        return GatewayEvent.VoiceParticipantUpdated(channel, patch)
    }

    private fun userPatch(value: JsonObject): UserPatch {
        val data = value.objectValue("data") ?: JsonObject(emptyMap())
        return UserPatch(
            username = data.string("username"),
            displayName = data.string("display_name", "displayName"),
            status = data.objectValue("status")?.let { decodeDto<UserStatusDto>(it) }
                ?.let(GatewayModelMapper::userStatus),
            online = data.boolean("online"),
            relationship = data.string("relationship"),
            clearedFields = value.clear(),
            autoAway = (data["auto_away"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull,
        )
    }

    private fun channelPatch(value: JsonObject): ChannelPatch {
        val data = value.objectValue("data") ?: JsonObject(emptyMap())
        return ChannelPatch(
            name = data.string("name"),
            description = data.string("description"),
            lastMessageId = data.string("last_message_id", "lastMessageId"),
            ownerId = data.string("owner"),
            nsfw = data.boolean("nsfw"),
            defaultPermissions = (data["default_permissions"] as? JsonObject)
                ?.let { decodeDto<PermissionOverrideDto>(it) }
                ?.let { PermissionOverride(it.a, it.d) },
            rolePermissions = (data["role_permissions"] as? JsonObject)
                ?.mapNotNull { (roleId, element) ->
                    (element as? JsonObject)
                        ?.let { decodeDto<PermissionOverrideDto>(it) }
                        ?.let { roleId to PermissionOverride(it.a, it.d) }
                }
                ?.toMap(),
            clearedFields = value.clear(),
        )
    }

    private fun serverPatch(value: JsonObject): ServerPatch {
        val data = value.objectValue("data") ?: JsonObject(emptyMap())
        return ServerPatch(
            name = data.string("name"), description = data.string("description"), ownerId = data.string("owner"),
            channelIds = data.array("channels")?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
            categories = data["categories"]?.let { runCatching { json.decodeFromJsonElement<List<CategoryDto>>(it) }.getOrNull() }
                ?.map { Category(it.id, it.title, it.channels) },
            clearedFields = value.clear(),
        )
    }

    private fun memberPatch(value: JsonObject): MemberPatch {
        val data = value.objectValue("data") ?: JsonObject(emptyMap())
        return MemberPatch(
            data.string("nickname"),
            data.string("pronouns"),
            data.array("roles")?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
            data.string("timeout"),
            value.clear()
        )
    }

    private inline fun <reified T> decodeDto(value: JsonElement): T? =
        runCatching { json.decodeFromJsonElement<T>(value) }.getOrNull()

    private companion object {
        val MESSAGE_EVENT_TYPES: Set<String> = setOf(
            "Message",
            "MessageUpdate",
            "MessageDelete",
            "MessageAppend",
            "MessageReact",
            "MessageUnreact",
            "MessageRemoveReaction",
        )

        val EVENT_TYPES: Set<String> = setOf(
            "Message",
            "MessageUpdate",
            "MessageDelete",
            "MessageAppend",
            "MessageReact",
            "MessageUnreact",
            "MessageRemoveReaction",
            "ChannelAck",
            "ChannelStartTyping",
            "ChannelStopTyping",
            "ChannelCreate",
            "ChannelUpdate",
            "ChannelDelete",
            "ChannelGroupJoin",
            "ChannelGroupLeave",
            "ServerCreate",
            "ServerUpdate",
            "ServerDelete",
            "ServerRoleUpdate",
            "ServerRoleDelete",
            "UserUpdate",
            "ServerMemberJoin",
            "ServerMemberUpdate",
            "ServerMemberLeave",
            "UserPlatformWipe",
            "VoiceChannelJoin",
            "VoiceChannelLeave",
            "VoiceChannelMove",
            "UserVoiceStateUpdate",
        )
    }
}

private fun JsonObject.id(): String? = string("id", "_id")
private fun JsonObject.channelId(): String? = string("channel", "channel_id", "channelId")
private fun JsonObject.emojiId(): String? = string("emoji", "emoji_id", "emojiId")
private fun JsonObject.string(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { key -> (this[key] as? JsonPrimitive)?.contentOrNull }

private fun JsonObject.requiredString(key: String): String? = string(key)?.takeIf(String::isNotBlank)
private fun JsonObject.boolean(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
private fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray
private fun JsonObject.objectValue(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.clear(): Set<String> =
    array("clear").orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet()
