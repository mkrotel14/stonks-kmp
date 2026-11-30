package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageDraft(
    val key: MessageDraftKey,
    val version: Int = CURRENT_VERSION,
    val content: String = "",
    val replies: List<ReplyIntent> = emptyList(),
    val attachments: List<DraftAttachment> = emptyList(),
    val updatedAt: String,
) {
    public companion object {
        public const val CURRENT_VERSION: Int = 1
    }
}
