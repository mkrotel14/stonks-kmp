package com.rdxlabs.stonks.feature.messaging.data.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object MessageSystemDtoSerializer : KSerializer<MessageSystemDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): MessageSystemDto = decoder.decodeVariant { type, value ->
        when (type) {
            "text" -> decode(MessageSystemDto.Text.serializer(), value)
            "user_added" -> decode(MessageSystemDto.UserAdded.serializer(), value)
            "user_remove" -> decode(MessageSystemDto.UserRemove.serializer(), value)
            "user_joined" -> decode(MessageSystemDto.UserJoined.serializer(), value)
            "user_left" -> decode(MessageSystemDto.UserLeft.serializer(), value)
            "user_kicked" -> decode(MessageSystemDto.UserKicked.serializer(), value)
            "user_banned" -> decode(MessageSystemDto.UserBanned.serializer(), value)
            "channel_renamed" -> decode(MessageSystemDto.ChannelRenamed.serializer(), value)
            "channel_description_changed" -> decode(MessageSystemDto.ChannelDescriptionChanged.serializer(), value)
            "channel_icon_changed" -> decode(MessageSystemDto.ChannelIconChanged.serializer(), value)
            "channel_ownership_changed" -> decode(MessageSystemDto.ChannelOwnershipChanged.serializer(), value)
            "message_pinned" -> decode(MessageSystemDto.MessagePinned.serializer(), value)
            "message_unpinned" -> decode(MessageSystemDto.MessageUnpinned.serializer(), value)
            "call_started" -> decode(MessageSystemDto.CallStarted.serializer(), value)
            else -> MessageSystemDto.Unknown(type, value.attributes())
        }
    }

    override fun serialize(encoder: Encoder, value: MessageSystemDto) {
        when (value) {
            is MessageSystemDto.Text -> encoder.encodeVariant("text", MessageSystemDto.Text.serializer(), value)
            is MessageSystemDto.UserAdded -> encoder.encodeVariant(
                "user_added",
                MessageSystemDto.UserAdded.serializer(),
                value
            )

            is MessageSystemDto.UserRemove -> encoder.encodeVariant(
                "user_remove",
                MessageSystemDto.UserRemove.serializer(),
                value
            )

            is MessageSystemDto.UserJoined -> encoder.encodeVariant(
                "user_joined",
                MessageSystemDto.UserJoined.serializer(),
                value
            )

            is MessageSystemDto.UserLeft -> encoder.encodeVariant(
                "user_left",
                MessageSystemDto.UserLeft.serializer(),
                value
            )

            is MessageSystemDto.UserKicked -> encoder.encodeVariant(
                "user_kicked",
                MessageSystemDto.UserKicked.serializer(),
                value
            )

            is MessageSystemDto.UserBanned -> encoder.encodeVariant(
                "user_banned",
                MessageSystemDto.UserBanned.serializer(),
                value
            )

            is MessageSystemDto.ChannelRenamed -> encoder.encodeVariant(
                "channel_renamed",
                MessageSystemDto.ChannelRenamed.serializer(),
                value
            )

            is MessageSystemDto.ChannelDescriptionChanged -> encoder.encodeVariant(
                "channel_description_changed",
                MessageSystemDto.ChannelDescriptionChanged.serializer(),
                value
            )

            is MessageSystemDto.ChannelIconChanged -> encoder.encodeVariant(
                "channel_icon_changed",
                MessageSystemDto.ChannelIconChanged.serializer(),
                value
            )

            is MessageSystemDto.ChannelOwnershipChanged -> encoder.encodeVariant(
                "channel_ownership_changed",
                MessageSystemDto.ChannelOwnershipChanged.serializer(),
                value
            )

            is MessageSystemDto.MessagePinned -> encoder.encodeVariant(
                "message_pinned",
                MessageSystemDto.MessagePinned.serializer(),
                value
            )

            is MessageSystemDto.MessageUnpinned -> encoder.encodeVariant(
                "message_unpinned",
                MessageSystemDto.MessageUnpinned.serializer(),
                value
            )

            is MessageSystemDto.CallStarted -> encoder.encodeVariant(
                "call_started",
                MessageSystemDto.CallStarted.serializer(),
                value
            )

            is MessageSystemDto.Unknown -> encoder.encodeUnknownVariant(value.type, value.attributes)
        }
    }
}

internal object MessageFileMetadataDtoSerializer : KSerializer<MessageFileMetadataDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): MessageFileMetadataDto = decoder.decodeVariant { type, value ->
        when (type) {
            "File" -> MessageFileMetadataDto.File
            "Text" -> MessageFileMetadataDto.Text
            "Image" -> decode(MessageFileMetadataDto.Image.serializer(), value)
            "Video" -> decode(MessageFileMetadataDto.Video.serializer(), value)
            "Audio" -> MessageFileMetadataDto.Audio
            else -> MessageFileMetadataDto.Unknown(type, value.attributes())
        }
    }

    override fun serialize(encoder: Encoder, value: MessageFileMetadataDto) {
        when (value) {
            MessageFileMetadataDto.File -> encoder.encodeUnknownVariant("File", emptyMap())
            MessageFileMetadataDto.Text -> encoder.encodeUnknownVariant("Text", emptyMap())
            is MessageFileMetadataDto.Image -> encoder.encodeVariant(
                "Image",
                MessageFileMetadataDto.Image.serializer(),
                value
            )

            is MessageFileMetadataDto.Video -> encoder.encodeVariant(
                "Video",
                MessageFileMetadataDto.Video.serializer(),
                value
            )

            MessageFileMetadataDto.Audio -> encoder.encodeUnknownVariant("Audio", emptyMap())
            is MessageFileMetadataDto.Unknown -> encoder.encodeUnknownVariant(value.type, value.attributes)
        }
    }
}

internal object MessageEmbedDtoSerializer : KSerializer<MessageEmbedDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): MessageEmbedDto = decoder.decodeVariant { type, value ->
        when (type) {
            "Website" -> decode(MessageEmbedDto.Website.serializer(), value)
            "Image" -> decode(MessageEmbedDto.Image.serializer(), value)
            "Video" -> decode(MessageEmbedDto.Video.serializer(), value)
            "Text" -> decode(MessageEmbedDto.Text.serializer(), value)
            "None" -> MessageEmbedDto.None
            else -> MessageEmbedDto.Unknown(type, value.attributes())
        }
    }

    override fun serialize(encoder: Encoder, value: MessageEmbedDto) {
        when (value) {
            is MessageEmbedDto.Website -> encoder.encodeVariant("Website", MessageEmbedDto.Website.serializer(), value)
            is MessageEmbedDto.Image -> encoder.encodeVariant("Image", MessageEmbedDto.Image.serializer(), value)
            is MessageEmbedDto.Video -> encoder.encodeVariant("Video", MessageEmbedDto.Video.serializer(), value)
            is MessageEmbedDto.Text -> encoder.encodeVariant("Text", MessageEmbedDto.Text.serializer(), value)
            MessageEmbedDto.None -> encoder.encodeUnknownVariant("None", emptyMap())
            is MessageEmbedDto.Unknown -> encoder.encodeUnknownVariant(value.type, value.attributes)
        }
    }
}

internal object MessageEmbedSpecialDtoSerializer : KSerializer<MessageEmbedSpecialDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): MessageEmbedSpecialDto = decoder.decodeVariant { type, value ->
        when (type) {
            "None" -> MessageEmbedSpecialDto.None
            "GIF" -> MessageEmbedSpecialDto.Gif
            "YouTube" -> decode(MessageEmbedSpecialDto.YouTube.serializer(), value)
            "Lightspeed" -> decode(MessageEmbedSpecialDto.Lightspeed.serializer(), value)
            "Twitch" -> decode(MessageEmbedSpecialDto.Twitch.serializer(), value)
            "Spotify" -> decode(MessageEmbedSpecialDto.Spotify.serializer(), value)
            "Soundcloud" -> MessageEmbedSpecialDto.Soundcloud
            "Bandcamp" -> decode(MessageEmbedSpecialDto.Bandcamp.serializer(), value)
            "AppleMusic" -> decode(MessageEmbedSpecialDto.AppleMusic.serializer(), value)
            "Streamable" -> decode(MessageEmbedSpecialDto.Streamable.serializer(), value)
            else -> MessageEmbedSpecialDto.Unknown(type, value.attributes())
        }
    }

    override fun serialize(encoder: Encoder, value: MessageEmbedSpecialDto) {
        when (value) {
            MessageEmbedSpecialDto.None -> encoder.encodeUnknownVariant("None", emptyMap())
            MessageEmbedSpecialDto.Gif -> encoder.encodeUnknownVariant("GIF", emptyMap())
            is MessageEmbedSpecialDto.YouTube -> encoder.encodeVariant(
                "YouTube",
                MessageEmbedSpecialDto.YouTube.serializer(),
                value
            )

            is MessageEmbedSpecialDto.Lightspeed -> encoder.encodeVariant(
                "Lightspeed",
                MessageEmbedSpecialDto.Lightspeed.serializer(),
                value
            )

            is MessageEmbedSpecialDto.Twitch -> encoder.encodeVariant(
                "Twitch",
                MessageEmbedSpecialDto.Twitch.serializer(),
                value
            )

            is MessageEmbedSpecialDto.Spotify -> encoder.encodeVariant(
                "Spotify",
                MessageEmbedSpecialDto.Spotify.serializer(),
                value
            )

            MessageEmbedSpecialDto.Soundcloud -> encoder.encodeUnknownVariant("Soundcloud", emptyMap())
            is MessageEmbedSpecialDto.Bandcamp -> encoder.encodeVariant(
                "Bandcamp",
                MessageEmbedSpecialDto.Bandcamp.serializer(),
                value
            )

            is MessageEmbedSpecialDto.AppleMusic -> encoder.encodeVariant(
                "AppleMusic",
                MessageEmbedSpecialDto.AppleMusic.serializer(),
                value
            )

            is MessageEmbedSpecialDto.Streamable -> encoder.encodeVariant(
                "Streamable",
                MessageEmbedSpecialDto.Streamable.serializer(),
                value
            )

            is MessageEmbedSpecialDto.Unknown -> encoder.encodeUnknownVariant(value.type, value.attributes)
        }
    }
}

private inline fun <T> Decoder.decodeVariant(block: JsonDecoder.(String, JsonObject) -> T): T {
    val jsonDecoder =
        this as? JsonDecoder ?: throw SerializationException("Message variants can only be decoded from JSON")
    val value = jsonDecoder.decodeJsonElement().jsonObject
    val type = value["type"]?.jsonPrimitive?.contentOrNull
        ?: throw SerializationException("Message variant is missing its type")
    return jsonDecoder.block(type, value)
}

private fun <T> JsonDecoder.decode(serializer: KSerializer<T>, value: JsonElement): T =
    json.decodeFromJsonElement(serializer, value)

private fun JsonObject.attributes(): Map<String, String> =
    filterKeys { it != "type" }.mapValues { (_, value) ->
        (value as? JsonPrimitive)?.contentOrNull ?: value.toString()
    }

private fun Encoder.encodeUnknownVariant(type: String, attributes: Map<String, String>) {
    val jsonEncoder =
        this as? JsonEncoder ?: throw SerializationException("Message variants can only be encoded as JSON")
    jsonEncoder.encodeJsonElement(buildJsonObject {
        put("type", JsonPrimitive(type))
        attributes.forEach { (key, value) -> put(key, JsonPrimitive(value)) }
    })
}

private fun <T> Encoder.encodeVariant(type: String, serializer: KSerializer<T>, value: T) {
    val jsonEncoder =
        this as? JsonEncoder ?: throw SerializationException("Message variants can only be encoded as JSON")
    val fields = jsonEncoder.json.encodeToJsonElement(serializer, value).jsonObject
    jsonEncoder.encodeJsonElement(buildJsonObject {
        put("type", JsonPrimitive(type))
        fields.forEach { (key, field) -> put(key, field) }
    })
}
