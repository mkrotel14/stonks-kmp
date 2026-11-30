package com.rdxlabs.stonks.feature.messaging.data.dto.draft

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredMessageDraftDto(
    val schemaVersion: Int = SCHEMA_VERSION,
    val draftVersion: Int = 1,
    val content: String = "",
    val replies: List<StoredReplyIntentDto> = emptyList(),
    val attachments: List<StoredDraftAttachmentDto> = emptyList(),
    val updatedAt: String = "",
) {
    companion object {
        const val SCHEMA_VERSION: Int = 1
    }
}

@Serializable
internal data class StoredReplyIntentDto(
    val messageId: String,
    val mentionAuthor: Boolean = false,
    val failIfNotExists: Boolean = true,
)

@Serializable
internal data class StoredDraftAttachmentDto(
    val filename: String = "",
    val contentType: String = "",
    val sizeBytes: Long = 0,
    val uploadedAttachmentId: String? = null,
)

@Serializable
internal data class StoredMessageDraftIndexDto(
    val schemaVersion: Int = SCHEMA_VERSION,
    val entries: List<StoredMessageDraftIndexEntryDto> = emptyList(),
) {
    companion object {
        const val SCHEMA_VERSION: Int = 1
    }
}

@Serializable
internal data class StoredMessageDraftIndexEntryDto(
    val channelId: String,
    val updatedAt: String = "",
)
