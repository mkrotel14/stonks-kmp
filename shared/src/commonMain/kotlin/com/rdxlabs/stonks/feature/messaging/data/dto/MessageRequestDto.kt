@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.messaging.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class SendMessageRequestDto(
    val nonce: String? = null,
    val content: String? = null,
    val attachments: List<String>? = null,
    val replies: List<MessageReplyIntentDto>? = null,
    val embeds: List<SendableMessageEmbedDto>? = null,
    val masquerade: MessageMasqueradeDto? = null,
    val interactions: MessageInteractionsDto? = null,
    val flags: Long? = null,
)

@Serializable
internal data class MessageReplyIntentDto(
    val id: String,
    val mention: Boolean,
    @SerialName("fail_if_not_exists") @JsonNames("failIfNotExists") val failIfNotExists: Boolean? = null,
)

@Serializable
internal data class SendableMessageEmbedDto(
    @SerialName("icon_url") @JsonNames("iconUrl") val iconUrl: String? = null,
    val url: String? = null,
    val title: String? = null,
    val description: String? = null,
    val media: String? = null,
    val colour: String? = null,
)

@Serializable
internal data class EditMessageRequestDto(
    val content: String? = null,
    val embeds: List<SendableMessageEmbedDto>? = null,
)

@Serializable
internal data class SearchMessagesRequestDto(
    val query: String? = null,
    val pinned: Boolean? = null,
    val limit: Long? = null,
    val before: String? = null,
    val after: String? = null,
    val sort: MessageSortDto = MessageSortDto.Relevance,
    @SerialName("include_users") @JsonNames("includeUsers") val includeUsers: Boolean? = null,
)

@Serializable
internal data class QueryMessagesRequestDto(
    val limit: Long? = null,
    val before: String? = null,
    val after: String? = null,
    val sort: MessageSortDto? = null,
    val nearby: String? = null,
    @SerialName("include_users") @JsonNames("includeUsers") val includeUsers: Boolean? = null,
)

@Serializable
internal enum class MessageSortDto {
    Relevance,
    Latest,
    Oldest,
}

@Serializable
internal data class BulkDeleteMessagesRequestDto(
    val ids: List<String>,
)

@Serializable
internal data class RemoveReactionRequestDto(
    @SerialName("user_id") @JsonNames("userId") val userId: String? = null,
    @SerialName("remove_all") @JsonNames("removeAll") val removeAll: Boolean? = null,
)

@Serializable
internal data class MessageUploadResponseDto(
    val id: String,
)
