@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.messaging.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable(with = MessageEmbedDtoSerializer::class)
internal sealed interface MessageEmbedDto {
    @Serializable
    @SerialName("Website")
    data class Website(
        val url: String? = null,
        @SerialName("original_url") @JsonNames("originalUrl") val originalUrl: String? = null,
        val special: MessageEmbedSpecialDto? = null,
        val title: String? = null,
        val description: String? = null,
        val image: MessageEmbedImageDto? = null,
        val video: MessageEmbedVideoDto? = null,
        @SerialName("site_name") @JsonNames("siteName") val siteName: String? = null,
        @SerialName("icon_url") @JsonNames("iconUrl") val iconUrl: String? = null,
        val colour: String? = null,
    ) : MessageEmbedDto

    @Serializable
    @SerialName("Image")
    data class Image(
        val url: String,
        val width: Long,
        val height: Long,
        val size: MessageEmbedImageSizeDto,
    ) : MessageEmbedDto

    @Serializable
    @SerialName("Video")
    data class Video(
        val url: String,
        val width: Long,
        val height: Long,
    ) : MessageEmbedDto

    @Serializable
    @SerialName("Text")
    data class Text(
        @SerialName("icon_url") @JsonNames("iconUrl") val iconUrl: String? = null,
        val url: String? = null,
        val title: String? = null,
        val description: String? = null,
        val media: MessageFileDto? = null,
        val colour: String? = null,
    ) : MessageEmbedDto

    @Serializable
    @SerialName("None")
    data object None : MessageEmbedDto

    data class Unknown(
        val type: String,
        val attributes: Map<String, String> = emptyMap(),
    ) : MessageEmbedDto
}

@Serializable
internal data class MessageEmbedImageDto(
    val url: String,
    val width: Long,
    val height: Long,
    val size: MessageEmbedImageSizeDto,
)

@Serializable
internal data class MessageEmbedVideoDto(
    val url: String,
    val width: Long,
    val height: Long,
)

@Serializable
internal enum class MessageEmbedImageSizeDto {
    Large,
    Preview,
}

@Serializable(with = MessageEmbedSpecialDtoSerializer::class)
internal sealed interface MessageEmbedSpecialDto {
    @Serializable
    @SerialName("None")
    data object None : MessageEmbedSpecialDto

    @Serializable
    @SerialName("GIF")
    data object Gif : MessageEmbedSpecialDto

    @Serializable
    @SerialName("YouTube")
    data class YouTube(
        val id: String,
        @SerialName("creator_name") @JsonNames("creatorName") val creatorName: String? = null,
        @SerialName("creator_url") @JsonNames("creatorUrl") val creatorUrl: String? = null,
        val timestamp: String? = null,
    ) : MessageEmbedSpecialDto

    @Serializable
    @SerialName("Lightspeed")
    data class Lightspeed(
        @SerialName("content_type") @JsonNames("contentType") val contentType: String,
        val id: String,
    ) : MessageEmbedSpecialDto

    @Serializable
    @SerialName("Twitch")
    data class Twitch(
        @SerialName("content_type") @JsonNames("contentType") val contentType: String,
        val id: String,
    ) : MessageEmbedSpecialDto

    @Serializable
    @SerialName("Spotify")
    data class Spotify(
        @SerialName("content_type") @JsonNames("contentType") val contentType: String,
        val id: String,
    ) : MessageEmbedSpecialDto

    @Serializable
    @SerialName("Soundcloud")
    data object Soundcloud : MessageEmbedSpecialDto

    @Serializable
    @SerialName("Bandcamp")
    data class Bandcamp(
        @SerialName("content_type") @JsonNames("contentType") val contentType: String,
        val id: String,
    ) : MessageEmbedSpecialDto

    @Serializable
    @SerialName("AppleMusic")
    data class AppleMusic(
        @SerialName("album_id") @JsonNames("albumId") val albumId: String,
        @SerialName("track_id") @JsonNames("trackId") val trackId: String? = null,
    ) : MessageEmbedSpecialDto

    @Serializable
    @SerialName("Streamable")
    data class Streamable(val id: String) : MessageEmbedSpecialDto

    data class Unknown(
        val type: String,
        val attributes: Map<String, String> = emptyMap(),
    ) : MessageEmbedSpecialDto
}

@Serializable
internal enum class MessageLightspeedTypeDto {
    Channel,
}

@Serializable
internal enum class MessageTwitchTypeDto {
    Channel,
    Video,
    Clip,
}

@Serializable
internal enum class MessageBandcampTypeDto {
    Album,
    Track,
}
