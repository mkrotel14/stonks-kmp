package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageAttachment(
    val id: String,
    val tag: String,
    val filename: String,
    val contentType: String,
    val sizeBytes: Long,
    val metadata: Metadata = Metadata.File,
    val deleted: Boolean = false,
    val reported: Boolean = false,
    val messageId: String? = null,
    val userId: String? = null,
    val serverId: String? = null,
    val objectId: String? = null,
    val url: String? = null,
) {
    public sealed interface Metadata {
        public data object File : Metadata
        public data object Text : Metadata
        public data class Image(
            val width: Long,
            val height: Long,
            val thumbHash: ByteArray? = null,
            val animated: Boolean = false,
        ) : Metadata {
            override fun equals(other: Any?): Boolean =
                other is Image && width == other.width && height == other.height &&
                        thumbHash.contentEqualsNullable(other.thumbHash) && animated == other.animated

            override fun hashCode(): Int =
                31 * (31 * (31 * width.hashCode() + height.hashCode()) + (thumbHash?.contentHashCode() ?: 0)) +
                        animated.hashCode()
        }

        public data class Video(val width: Long, val height: Long) : Metadata
        public data object Audio : Metadata
    }
}

private fun ByteArray?.contentEqualsNullable(other: ByteArray?): Boolean =
    if (this == null || other == null) this === other else contentEquals(other)
