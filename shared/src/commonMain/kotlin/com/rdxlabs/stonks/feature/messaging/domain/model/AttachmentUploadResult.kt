package com.rdxlabs.stonks.feature.messaging.domain.model

public data class AttachmentUploadResult(
    val attachmentId: String,
    val filename: String,
    val contentType: String,
    val sizeBytes: Long,
)
