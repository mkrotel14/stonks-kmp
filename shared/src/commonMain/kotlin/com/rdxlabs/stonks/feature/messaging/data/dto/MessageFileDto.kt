@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.messaging.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class MessageFileDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val tag: String,
    val filename: String,
    val metadata: MessageFileMetadataDto,
    @SerialName("content_type") @JsonNames("contentType") val contentType: String,
    val size: Long,
    val deleted: Boolean? = null,
    val reported: Boolean? = null,
    @SerialName("message_id") @JsonNames("messageId") val messageId: String? = null,
    @SerialName("user_id") @JsonNames("userId") val userId: String? = null,
    @SerialName("server_id") @JsonNames("serverId") val serverId: String? = null,
    @SerialName("object_id") @JsonNames("objectId") val objectId: String? = null,
)

@Serializable(with = MessageFileMetadataDtoSerializer::class)
internal sealed interface MessageFileMetadataDto {
    @Serializable
    @SerialName("File")
    data object File : MessageFileMetadataDto

    @Serializable
    @SerialName("Text")
    data object Text : MessageFileMetadataDto

    @Serializable
    @SerialName("Image")
    data class Image(
        val width: Long,
        val height: Long,
        val thumbhash: List<Int>? = null,
        val animated: Boolean? = null,
    ) : MessageFileMetadataDto

    @Serializable
    @SerialName("Video")
    data class Video(
        val width: Long,
        val height: Long,
    ) : MessageFileMetadataDto

    @Serializable
    @SerialName("Audio")
    data object Audio : MessageFileMetadataDto

    data class Unknown(
        val type: String,
        val attributes: Map<String, String> = emptyMap(),
    ) : MessageFileMetadataDto
}
