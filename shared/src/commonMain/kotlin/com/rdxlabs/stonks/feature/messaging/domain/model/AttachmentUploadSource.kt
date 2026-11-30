package com.rdxlabs.stonks.feature.messaging.domain.model

public interface AttachmentUploadSource {
    public val filename: String
    public val contentType: String
    public val sizeBytes: Long

    /** Returns the next non-empty chunk, or null after all bytes have been consumed. */
    public suspend fun readChunk(maxBytes: Int): ByteArray?

    /** Releases source resources. Calling this more than once must be safe. */
    public suspend fun close()
}
