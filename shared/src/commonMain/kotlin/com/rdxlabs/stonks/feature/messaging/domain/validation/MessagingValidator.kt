package com.rdxlabs.stonks.feature.messaging.domain.validation

import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageInteractions
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSort
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.SendableEmbed

public object MessagingValidator {
    public fun validateId(value: String, field: String = "id"): List<MessagingValidationIssue> =
        if (isId(value)) emptyList() else listOf(issue(field, "must contain exactly 26 ASCII alphanumeric characters"))

    public fun validate(query: MessageQuery): List<MessagingValidationIssue> = buildList {
        if (query.limit !in PAGE_LIMIT_RANGE) add(issue("limit", "must be between 1 and 100"))
        when (query) {
            is MessageQuery.History -> {
                query.beforeMessageId?.let { addAll(validateId(it, "beforeMessageId")) }
                query.afterMessageId?.let { addAll(validateId(it, "afterMessageId")) }
                if (query.sort == MessageSort.RELEVANCE) add(issue("sort", "history cannot be sorted by relevance"))
            }

            is MessageQuery.Nearby -> addAll(validateId(query.messageId, "messageId"))
        }
    }

    public fun validate(request: MessageSearchRequest): List<MessagingValidationIssue> = buildList {
        request.query?.let {
            if (it.length !in 1..SEARCH_QUERY_MAX_LENGTH) add(issue("query", "must contain 1 to 64 characters"))
        }
        if (request.query != null && request.pinnedOnly) add(issue("pinnedOnly", "cannot be combined with query"))
        if (request.limit !in PAGE_LIMIT_RANGE) add(issue("limit", "must be between 1 and 100"))
        request.beforeMessageId?.let { addAll(validateId(it, "beforeMessageId")) }
        request.afterMessageId?.let { addAll(validateId(it, "afterMessageId")) }

    }

    public fun validate(request: SendMessageRequest, limits: MessagingLimits): List<MessagingValidationIssue> =
        buildList {
            addAll(validateId(request.channelId, "channelId"))
            if (request.content.isNullOrEmpty() && request.attachmentIds.isEmpty() && request.embeds.isEmpty()) {
                add(issue("request", "message must contain content, an attachment, or an embed"))
            }
            validatePayloadBytes(request.content, request.embeds, limits.maximumMessageBytes)
            validateIds(request.attachmentIds, "attachmentIds")
            if (request.attachmentIds.size > limits.maximumAttachments) {
                add(issue("attachmentIds", "must contain at most ${limits.maximumAttachments} attachments"))
            }
            if (request.attachmentIds.distinct().size != request.attachmentIds.size) {
                add(issue("attachmentIds", "must not contain duplicate attachment IDs"))
            }
            if (request.replies.size > limits.maximumReplies) add(
                issue(
                    "replies",
                    "must contain at most ${limits.maximumReplies} replies"
                )
            )
            request.replies.forEachIndexed { index, reply ->
                addAll(
                    validateId(
                        reply.messageId,
                        "replies[$index].messageId"
                    )
                )
            }
            if (request.replies.map { it.messageId }.distinct().size != request.replies.size) add(
                issue(
                    "replies",
                    "must not contain duplicate message IDs"
                )
            )
            validateEmbeds(request.embeds, limits.maximumEmbeds)
            request.masquerade?.let { validateMasquerade(it) }
            request.interactions?.let { validateInteractions(it, limits.maximumReactionOptions) }
            validateFlags(request.flags)
            addAll(validateIdempotencyKey(request.idempotencyKey, "idempotencyKey"))
            request.nonce?.let {
                if (it.length !in 1..IDEMPOTENCY_MAX_LENGTH) add(
                    issue(
                        "nonce",
                        "must contain 1 to 64 characters"
                    )
                )
            }
        }

    public fun validate(request: EditMessageRequest, limits: MessagingLimits): List<MessagingValidationIssue> =
        buildList {
            if (request.content == null && request.embeds == null) add(
                issue(
                    "request",
                    "must contain at least one change"
                )
            )
            request.content?.let { if (it.isEmpty()) add(issue("content", "must not be empty")) }
            validatePayloadBytes(request.content, request.embeds.orEmpty(), limits.maximumMessageBytes)
            request.embeds?.let { validateEmbeds(it, minOf(limits.maximumEmbeds, EDIT_EMBED_MAXIMUM)) }
        }

    public fun validateEmoji(value: String, field: String = "emoji"): List<MessagingValidationIssue> {
        val validCustomId = isId(value)
        val validUnicode = value.isNotEmpty() && value.length <= EMOJI_MAX_LENGTH &&
                value.none { it.isWhitespace() || it.isISOControl() } && containsEmojiCodePoint(value)
        return if (validCustomId || validUnicode) emptyList()
        else listOf(issue(field, "must be a 26-character custom emoji ID or a Unicode emoji"))
    }

    public fun validateIdempotencyKey(value: String, field: String = "idempotencyKey"): List<MessagingValidationIssue> =
        if (value.length in 1..IDEMPOTENCY_MAX_LENGTH && value.none(Char::isISOControl)) emptyList()
        else listOf(issue(field, "must contain 1 to 64 non-control characters"))

    public fun validateBulkDelete(messageIds: List<String>): List<MessagingValidationIssue> = buildList {
        if (messageIds.size !in PAGE_LIMIT_RANGE) add(issue("messageIds", "must contain 1 to 100 message IDs"))
        validateIds(messageIds, "messageIds")
        if (messageIds.distinct().size != messageIds.size) add(
            issue(
                "messageIds",
                "must not contain duplicate message IDs"
            )
        )
    }

    public fun validateAttachment(
        source: AttachmentUploadSource,
        limits: MessagingLimits
    ): List<MessagingValidationIssue> = buildList {
        if (source.filename.isBlank() || source.filename.length > FILENAME_MAX_LENGTH ||
            source.filename.any { it == '/' || it == '\\' || it.isISOControl() }
        ) add(issue("filename", "must be a safe filename containing 1 to 255 characters"))
        if (source.contentType.isBlank() || source.contentType.length > CONTENT_TYPE_MAX_LENGTH ||
            !source.contentType.contains('/') || source.contentType.any { it.isWhitespace() || it.isISOControl() }
        ) add(issue("contentType", "must be a valid media type containing at most 127 characters"))
        if (source.sizeBytes <= 0) add(issue("sizeBytes", "must be greater than zero"))
        limits.maximumAttachmentBytes?.let {
            if (source.sizeBytes > it) add(issue("sizeBytes", "must not exceed $it bytes"))
        }
    }

    private fun MutableList<MessagingValidationIssue>.validatePayloadBytes(
        content: String?,
        embeds: List<SendableEmbed>,
        maximumBytes: Int,
    ) {
        val bytes = content.orEmpty().encodeToByteArray().size + embeds.sumOf {
            it.description.orEmpty().encodeToByteArray().size
        }
        if (bytes > maximumBytes) add(
            issue(
                "content",
                "content and embed descriptions must total at most $maximumBytes UTF-8 bytes"
            )
        )
    }

    private fun MutableList<MessagingValidationIssue>.validateEmbeds(embeds: List<SendableEmbed>, maximum: Int) {
        if (embeds.size > maximum) add(issue("embeds", "must contain at most $maximum embeds"))
        embeds.forEachIndexed { index, embed ->
            validateOptionalLength(embed.iconUrl, "embeds[$index].iconUrl", 256)
            validateOptionalLength(embed.url, "embeds[$index].url", 256)
            validateOptionalLength(embed.title, "embeds[$index].title", 100)
            validateOptionalLength(embed.description, "embeds[$index].description", 2_000)
            embed.mediaFileId?.let { addAll(validateId(it, "embeds[$index].mediaFileId")) }
            validateColour(embed.colour, "embeds[$index].colour")
        }
    }

    private fun MutableList<MessagingValidationIssue>.validateMasquerade(value: MessageMasquerade) {
        validateOptionalLength(value.name, "masquerade.name", 32)
        validateOptionalLength(value.avatarUrl, "masquerade.avatarUrl", 256)
        validateColour(value.colour, "masquerade.colour")
    }

    private fun MutableList<MessagingValidationIssue>.validateInteractions(value: MessageInteractions, maximum: Int) {
        if (value.restrictReactions && value.reactionOptions.isEmpty()) add(
            issue(
                "interactions.restrictReactions",
                "requires at least one reaction option"
            )
        )
        if (value.reactionOptions.size > maximum) add(
            issue(
                "interactions.reactionOptions",
                "must contain at most $maximum reactions"
            )
        )
        value.reactionOptions.forEachIndexed { index, emoji ->
            addAll(
                validateEmoji(
                    emoji,
                    "interactions.reactionOptions[$index]"
                )
            )
        }
    }

    private fun MutableList<MessagingValidationIssue>.validateFlags(flags: MessageFlags) {
        if (flags.rawBits !in 0..KNOWN_FLAG_MASK) add(issue("flags", "contains unsupported bits"))
        if (flags.mentionsEveryone && flags.mentionsOnline) add(
            issue(
                "flags",
                "cannot mention everyone and online users together"
            )
        )
    }

    private fun MutableList<MessagingValidationIssue>.validateIds(values: List<String>, field: String) {
        values.forEachIndexed { index, id -> addAll(validateId(id, "$field[$index]")) }
    }

    private fun MutableList<MessagingValidationIssue>.validateOptionalLength(
        value: String?,
        field: String,
        maximum: Int
    ) {
        if (value != null && value.length !in 1..maximum) add(issue(field, "must contain 1 to $maximum characters"))
    }

    private fun MutableList<MessagingValidationIssue>.validateColour(value: String?, field: String) {
        if (value != null && (value.length !in 1..128 || !COLOUR_PATTERN.matches(value))) {
            add(issue(field, "must be a supported CSS colour or gradient containing 1 to 128 characters"))
        }
    }

    private fun containsEmojiCodePoint(value: String): Boolean {
        var index = 0
        while (index < value.length) {
            val first = value[index].code
            val codePoint = if (first in HIGH_SURROGATE_RANGE && index + 1 < value.length) {
                val second = value[index + 1].code
                if (second in LOW_SURROGATE_RANGE) {
                    index++
                    0x10000 + ((first - 0xD800) shl 10) + (second - 0xDC00)
                } else {
                    first
                }
            } else {
                first
            }
            if (codePoint in 0x1F000..0x1FAFF || codePoint in 0x2300..0x23FF ||
                codePoint in 0x2600..0x27BF || codePoint in 0x2B00..0x2BFF ||
                codePoint == 0x00A9 || codePoint == 0x00AE || codePoint == 0x203C ||
                codePoint == 0x2049 || codePoint == 0x2122 || codePoint == 0x2139 ||
                codePoint == 0x3030 || codePoint == 0x303D || codePoint == 0x3297 || codePoint == 0x3299
            ) return true
            index++
        }
        return false
    }

    private fun isId(value: String): Boolean = value.length == ID_LENGTH && value.all { it.isAsciiLetterOrDigit() }
    private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
    private fun issue(field: String, message: String): MessagingValidationIssue =
        MessagingValidationIssue(field, message)

    private val PAGE_LIMIT_RANGE: IntRange = 1..100
    private val HIGH_SURROGATE_RANGE: IntRange = 0xD800..0xDBFF
    private val LOW_SURROGATE_RANGE: IntRange = 0xDC00..0xDFFF
    private val COLOUR_PATTERN: Regex = Regex(
        """^(?:[a-z ]+|var\(--[a-z\d-]+\)|rgba?\([\d, ]+\)|#[a-f0-9]+|(repeating-)?(linear|conic|radial)-gradient\(([a-z ]+|var\(--[a-z\d-]+\)|rgba?\([\d, ]+\)|#[a-f0-9]+|\d+deg)([ ]+in[ ]+[a-z-]+([ ]+(shorter|longer|increasing|decreasing)[ ]+hue)?)?([ ]+(\d{1,3}%|0))?(,[ ]*([a-z ]+|var\(--[a-z\d-]+\)|rgba?\([\d, ]+\)|#[a-f0-9]+)([ ]+(\d{1,3}%|0))?)+\))$""",
        RegexOption.IGNORE_CASE,
    )
    private const val ID_LENGTH: Int = 26
    private const val SEARCH_QUERY_MAX_LENGTH: Int = 64
    private const val IDEMPOTENCY_MAX_LENGTH: Int = 64
    private const val EDIT_EMBED_MAXIMUM: Int = 10
    private const val EMOJI_MAX_LENGTH: Int = 128
    private const val FILENAME_MAX_LENGTH: Int = 255
    private const val CONTENT_TYPE_MAX_LENGTH: Int = 127
    private const val KNOWN_FLAG_MASK: Long = 7
}
