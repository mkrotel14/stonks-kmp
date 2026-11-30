package com.rdxlabs.stonks.feature.messaging.domain.validation

public data class MessagingLimits(
    val maximumMessageBytes: Int,
    val maximumAttachments: Int,
    val maximumEmbeds: Int,
    val maximumReplies: Int,
    val maximumReactionOptions: Int,
    val maximumAttachmentBytes: Long? = null,
) {
    init {
        require(maximumMessageBytes >= 1)
        require(maximumAttachments >= 0)
        require(maximumEmbeds >= 0)
        require(maximumReplies >= 0)
        require(maximumReactionOptions >= 0)
        require(maximumAttachmentBytes == null || maximumAttachmentBytes >= 0)
    }
}
