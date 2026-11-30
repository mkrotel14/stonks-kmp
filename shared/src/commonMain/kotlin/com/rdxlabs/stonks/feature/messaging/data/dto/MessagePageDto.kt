package com.rdxlabs.stonks.feature.messaging.data.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

@Serializable(with = MessagePageDtoSerializer::class)
internal data class MessagePageDto(
    val messages: List<MessageDto>,
    val users: List<MessageUserReferenceDto> = emptyList(),
    val members: List<MessageMemberReferenceDto> = emptyList(),
    val includesReferences: Boolean = false,
)

@Serializable
private data class MessagePageEnvelopeDto(
    val messages: List<MessageDto>,
    val users: List<MessageUserReferenceDto>,
    val members: List<MessageMemberReferenceDto>? = null,
)

internal object MessagePageDtoSerializer : KSerializer<MessagePageDto> {
    override val descriptor: SerialDescriptor = MessagePageEnvelopeDto.serializer().descriptor

    override fun deserialize(decoder: Decoder): MessagePageDto {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw SerializationException("Message pages can only be decoded from JSON")
        val element = jsonDecoder.decodeJsonElement()
        return if (element is JsonArray) {
            MessagePageDto(
                messages = jsonDecoder.json.decodeFromJsonElement(
                    ListSerializer(MessageDto.serializer()),
                    element,
                ),
            )
        } else {
            val envelope = jsonDecoder.json.decodeFromJsonElement(MessagePageEnvelopeDto.serializer(), element)
            MessagePageDto(
                messages = envelope.messages,
                users = envelope.users,
                members = envelope.members.orEmpty(),
                includesReferences = true,
            )
        }
    }

    override fun serialize(encoder: Encoder, value: MessagePageDto) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw SerializationException("Message pages can only be encoded as JSON")
        val element = if (value.includesReferences) {
            jsonEncoder.json.encodeToJsonElement(
                MessagePageEnvelopeDto.serializer(),
                MessagePageEnvelopeDto(value.messages, value.users, value.members),
            )
        } else {
            jsonEncoder.json.encodeToJsonElement(ListSerializer(MessageDto.serializer()), value.messages)
        }
        jsonEncoder.encodeJsonElement(element)
    }
}
