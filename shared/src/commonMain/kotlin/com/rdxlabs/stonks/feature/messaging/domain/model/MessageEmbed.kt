package com.rdxlabs.stonks.feature.messaging.domain.model

public sealed interface MessageEmbed {
    public data class Website(
        val url: String? = null,
        val originalUrl: String? = null,
        val special: Special? = null,
        val title: String? = null,
        val description: String? = null,
        val image: Image? = null,
        val video: Video? = null,
        val siteName: String? = null,
        val iconUrl: String? = null,
        val colour: String? = null,
    ) : MessageEmbed

    public data class Image(val url: String, val width: Long, val height: Long, val size: Size) : MessageEmbed
    public data class Video(val url: String, val width: Long, val height: Long) : MessageEmbed
    public data class Text(
        val iconUrl: String? = null,
        val url: String? = null,
        val title: String? = null,
        val description: String? = null,
        val media: MessageAttachment? = null,
        val colour: String? = null,
    ) : MessageEmbed

    public data object None : MessageEmbed

    public enum class Size { LARGE, PREVIEW }

    public sealed interface Special {
        public data object None : Special
        public data object Gif : Special
        public data class YouTube(
            val id: String,
            val creatorName: String? = null,
            val creatorUrl: String? = null,
            val timestamp: String? = null,
        ) : Special

        public data class Lightspeed(val contentType: String, val id: String) : Special
        public data class Twitch(val contentType: String, val id: String) : Special
        public data class Spotify(val contentType: String, val id: String) : Special
        public data object SoundCloud : Special
        public data class Bandcamp(val contentType: String, val id: String) : Special
        public data class AppleMusic(val albumId: String, val trackId: String? = null) : Special
        public data class Streamable(val id: String) : Special
        public data class Unknown(val type: String, val attributes: Map<String, String> = emptyMap()) : Special
    }
}
