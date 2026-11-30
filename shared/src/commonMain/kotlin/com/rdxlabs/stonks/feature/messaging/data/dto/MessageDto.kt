@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.messaging.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class MessageDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val nonce: String? = null,
    val channel: String,
    val author: String? = null,
    val user: MessageUserReferenceDto? = null,
    val member: MessageMemberReferenceDto? = null,
    val webhook: MessageWebhookDto? = null,
    val content: String? = null,
    val system: MessageSystemDto? = null,
    val attachments: List<MessageFileDto>? = null,
    val edited: String? = null,
    val embeds: List<MessageEmbedDto>? = null,
    val mentions: List<String>? = null,
    @SerialName("role_mentions") @JsonNames("roleMentions") val roleMentions: List<String>? = null,
    val replies: List<String>? = null,
    val reactions: Map<String, List<String>> = emptyMap(),
    val interactions: MessageInteractionsDto = MessageInteractionsDto(),
    val masquerade: MessageMasqueradeDto? = null,
    val pinned: Boolean? = null,
    val flags: Long = 0,
)

@Serializable
internal data class MessageWebhookDto(
    val name: String,
    val avatar: String? = null,
)

@Serializable
internal data class MessageMasqueradeDto(
    val name: String? = null,
    val avatar: String? = null,
    val colour: String? = null,
)

@Serializable
internal data class MessageInteractionsDto(
    val reactions: List<String>? = null,
    @SerialName("restrict_reactions") @JsonNames("restrictReactions") val restrictReactions: Boolean = false,
)

@Serializable(with = MessageSystemDtoSerializer::class)
internal sealed interface MessageSystemDto {
    @Serializable
    @SerialName("text")
    data class Text(val content: String) : MessageSystemDto

    @Serializable
    @SerialName("user_added")
    data class UserAdded(val id: String, val by: String) : MessageSystemDto

    @Serializable
    @SerialName("user_remove")
    data class UserRemove(val id: String, val by: String) : MessageSystemDto

    @Serializable
    @SerialName("user_joined")
    data class UserJoined(val id: String) : MessageSystemDto

    @Serializable
    @SerialName("user_left")
    data class UserLeft(val id: String) : MessageSystemDto

    @Serializable
    @SerialName("user_kicked")
    data class UserKicked(val id: String) : MessageSystemDto

    @Serializable
    @SerialName("user_banned")
    data class UserBanned(val id: String) : MessageSystemDto

    @Serializable
    @SerialName("channel_renamed")
    data class ChannelRenamed(val name: String, val by: String) : MessageSystemDto

    @Serializable
    @SerialName("channel_description_changed")
    data class ChannelDescriptionChanged(val by: String) : MessageSystemDto

    @Serializable
    @SerialName("channel_icon_changed")
    data class ChannelIconChanged(val by: String) : MessageSystemDto

    @Serializable
    @SerialName("channel_ownership_changed")
    data class ChannelOwnershipChanged(val from: String, val to: String) : MessageSystemDto

    @Serializable
    @SerialName("message_pinned")
    data class MessagePinned(val id: String, val by: String) : MessageSystemDto

    @Serializable
    @SerialName("message_unpinned")
    data class MessageUnpinned(val id: String, val by: String) : MessageSystemDto

    @Serializable
    @SerialName("call_started")
    data class CallStarted(
        val by: String,
        @SerialName("finished_at") @JsonNames("finishedAt") val finishedAt: String? = null,
    ) : MessageSystemDto

    data class Unknown(
        val type: String,
        val attributes: Map<String, String> = emptyMap(),
    ) : MessageSystemDto
}
