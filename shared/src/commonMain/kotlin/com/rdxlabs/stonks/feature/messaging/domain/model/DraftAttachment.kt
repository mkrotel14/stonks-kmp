package com.rdxlabs.stonks.feature.messaging.domain.model

public data class DraftAttachment(
    val localReference: String,
    val filename: String,
    val contentType: String,
    val sizeBytes: Long,
    val uploadedAttachmentId: String? = null,
)
