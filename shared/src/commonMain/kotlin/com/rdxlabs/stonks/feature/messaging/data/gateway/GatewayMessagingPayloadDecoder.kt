package com.rdxlabs.stonks.feature.messaging.data.gateway

import com.rdxlabs.stonks.feature.messaging.data.dto.MessageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageEmbedDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageMasqueradeDto
import com.rdxlabs.stonks.feature.messaging.data.mapper.MessageResponseMapper
import com.rdxlabs.stonks.feature.messaging.data.mapper.toDomain
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePatch
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageReaction
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageValueChange
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.longOrNull

internal class GatewayMessagingPayloadDecoder(
    private val json: Json,
) {
    fun decode(value: JsonObject): MessagingGatewayMutation? {
        return try {
            when (value.string("type")) {
                "Message" -> MessagingGatewayMutation.Created(
                    MessageResponseMapper.message(json.decodeFromJsonElement(MessageDto.serializer(), value)),
                )

                "MessageUpdate" -> update(value)
                "MessageAppend" -> append(value)
                "MessageDelete" -> MessagingGatewayMutation.Deleted(
                    channelId = value.string("channel") ?: return null,
                    messageId = value.string("id", "_id") ?: return null,
                )

                "MessageReact" -> reaction(value, added = true)
                "MessageUnreact" -> reaction(value, added = false)
                "MessageRemoveReaction" -> MessagingGatewayMutation.ReactionRemovedAll(
                    channelId = value.string("channel", "channel_id", "channelId") ?: return null,
                    messageId = value.string("id", "_id") ?: return null,
                    emoji = value.string("emoji", "emoji_id", "emojiId") ?: return null,
                )

                else -> null
            }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    private fun update(value: JsonObject): MessagingGatewayMutation? {
        val channelId = value.string("channel") ?: return null
        val messageId = value.string("id", "_id") ?: return null
        val data = value["data"] as? JsonObject ?: return null
        val clear = (value["clear"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.lowercase() }
            .toSet()
        val reactions = data["reactions"]?.let { element ->
            val decoded = json.decodeFromJsonElement(
                MapSerializer(String.serializer(), ListSerializer(String.serializer())),
                element,
            )
            decoded.map { (emoji, users) -> MessageReaction(emoji, users.toSet()) }
        }
        val embeds = data["embeds"]?.let { element ->
            json.decodeFromJsonElement(ListSerializer(MessageEmbedDto.serializer()), element).map { it.toDomain() }
        }
        val masquerade = data["masquerade"]?.let { element ->
            json.decodeFromJsonElement(MessageMasqueradeDto.serializer(), element).toDomain()
        }
        return MessagingGatewayMutation.Updated(
            channelId = channelId,
            messageId = messageId,
            patch = MessagePatch(
                content = change(data.string("content"), "content" in data, "content" in clear),
                editedAt = change(data.string("edited"), "edited" in data, "edited" in clear),
                pinned = change(data.boolean("pinned"), "pinned" in data, "pinned" in clear),
                reactions = change(reactions, "reactions" in data, "reactions" in clear),
                embeds = change(embeds, "embeds" in data, "embeds" in clear),
                masquerade = change(masquerade, "masquerade" in data, "masquerade" in clear),
                flags = change(
                    data.long("flags")?.let(::MessageFlags),
                    "flags" in data,
                    "flags" in clear,
                ),
            ),
        )
    }

    private fun append(value: JsonObject): MessagingGatewayMutation? {
        val channelId = value.string("channel") ?: return null
        val messageId = value.string("id", "_id") ?: return null
        val append = value["append"] as? JsonObject ?: return null
        val element = append["embeds"] ?: return null
        val embeds = json.decodeFromJsonElement(ListSerializer(MessageEmbedDto.serializer()), element)
            .map { it.toDomain() }
        return MessagingGatewayMutation.EmbedsAppended(channelId, messageId, embeds)
    }

    private fun reaction(value: JsonObject, added: Boolean): MessagingGatewayMutation? {
        val channelId = value.string("channel", "channel_id", "channelId") ?: return null
        val messageId = value.string("id", "_id") ?: return null
        val emoji = value.string("emoji", "emoji_id", "emojiId") ?: return null
        val userId = value.string("user", "user_id", "userId") ?: return null
        return if (added) {
            MessagingGatewayMutation.ReactionAdded(channelId, messageId, emoji, userId)
        } else {
            MessagingGatewayMutation.ReactionRemoved(channelId, messageId, emoji, userId)
        }
    }

    private fun <T> change(value: T?, present: Boolean, cleared: Boolean): MessageValueChange<T> = when {
        cleared -> MessageValueChange.Clear
        present && value != null -> MessageValueChange.Set(value)
        else -> MessageValueChange.Unchanged
    }
}

private fun JsonObject.string(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { key -> (this[key] as? JsonPrimitive)?.contentOrNull }

private fun JsonObject.boolean(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
