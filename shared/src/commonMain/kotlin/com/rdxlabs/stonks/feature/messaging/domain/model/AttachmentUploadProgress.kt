package com.rdxlabs.stonks.feature.messaging.domain.model

public data class AttachmentUploadProgress(
    val bytesUploaded: Long,
    val totalBytes: Long,
) {
    public val fraction: Double
        get() = if (totalBytes <= 0) 1.0 else (bytesUploaded.toDouble() / totalBytes).coerceIn(
            0.0,
            1.0
        )
}
