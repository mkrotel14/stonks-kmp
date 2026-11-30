package com.rdxlabs.stonks.feature.messaging.domain.validation

import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageFlags
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageInteractions
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSort
import com.rdxlabs.stonks.feature.messaging.domain.model.ReplyIntent
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.SendableEmbed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MessagingValidatorTest {
    private val id = "A0".repeat(13)
    private val limits = MessagingLimits(20, 2, 2, 2, 2, 10)

    @Test
    fun idsRequireExactlyTwentySixAsciiAlphanumericCharacters() {
        listOf("a".repeat(26), "Z".repeat(26), id).forEach { assertValid(MessagingValidator.validateId(it)) }
        listOf("a".repeat(25), "a".repeat(27), "a".repeat(25) + "-", "é".repeat(26), "１".repeat(26))
            .forEach { assertFields(MessagingValidator.validateId(it), "id") }
        assertFields(MessagingValidator.validateId("bad", "channelId"), "channelId")
    }

    @Test
    fun queryLimitsIdsAndHistorySortFollowProtocolRules() {
        listOf(1, 100).forEach { assertValid(MessagingValidator.validate(MessageQuery.History(limit = it))) }
        listOf(0, 101).forEach { assertFields(MessagingValidator.validate(MessageQuery.History(limit = it)), "limit") }
        assertFields(
            MessagingValidator.validate(
                MessageQuery.History("bad", "also-bad", MessageSort.RELEVANCE, 50)
            ),
            "beforeMessageId", "afterMessageId", "sort",
        )
        assertValid(MessagingValidator.validate(MessageQuery.Nearby(id, 1)))
        assertFields(MessagingValidator.validate(MessageQuery.Nearby("bad", 101)), "limit", "messageId")
    }

    @Test
    fun searchEnforcesTextCombinationPaginationAndCursorRules() {
        listOf("q", "q".repeat(64)).forEach {
            assertValid(MessagingValidator.validate(MessageSearchRequest(query = it, limit = 1)))
        }
        assertValid(MessagingValidator.validate(MessageSearchRequest(query = null, pinnedOnly = true, limit = 100)))
        assertFields(
            MessagingValidator.validate(
                MessageSearchRequest(
                    query = "",
                    pinnedOnly = true,
                    beforeMessageId = "bad",
                    afterMessageId = "bad",
                    limit = 0
                )
            ),
            "query", "pinnedOnly", "limit", "beforeMessageId", "afterMessageId",
        )
        assertFields(MessagingValidator.validate(MessageSearchRequest(query = "q".repeat(65))), "query")
    }

    @Test
    fun sendRequiresPayloadAndCountsUtf8BytesAcrossContentAndEmbedDescriptions() {
        assertFields(MessagingValidator.validate(send(content = null), limits), "request")
        assertValid(MessagingValidator.validate(send(content = "a".repeat(20)), limits))
        assertFields(MessagingValidator.validate(send(content = "é".repeat(11)), limits), "content")
        assertValid(
            MessagingValidator.validate(
                send(content = "12345", embeds = listOf(SendableEmbed(description = "123456789012345"))), limits
            )
        )
        assertFields(
            MessagingValidator.validate(
                send(content = "123456", embeds = listOf(SendableEmbed(description = "123456789012345"))), limits
            ),
            "content",
        )
    }

    @Test
    fun sendValidatesAttachmentReplyAndEmbedProtocolConstraintsInStableOrder() {
        val request = send(
            attachmentIds = listOf("bad", "bad", id),
            replies = listOf(ReplyIntent("bad"), ReplyIntent(id), ReplyIntent(id)),
            embeds = listOf(
                SendableEmbed(iconUrl = "", title = "t".repeat(101), mediaFileId = "bad", colour = "not@colour"),
                SendableEmbed(),
                SendableEmbed(),
            ),
        )
        assertFields(
            MessagingValidator.validate(request, limits),
            "attachmentIds[0]", "attachmentIds[1]", "attachmentIds", "attachmentIds",
            "replies", "replies[0].messageId", "replies", "embeds", "embeds[0].iconUrl",
            "embeds[0].title", "embeds[0].mediaFileId", "embeds[0].colour",
        )
    }

    @Test
    fun sendValidatesMasqueradeInteractionsFlagsIdempotencyAndNonce() {
        val request = send(
            masquerade = MessageMasquerade(name = "", avatarUrl = "a".repeat(257), colour = "#gg"),
            interactions = MessageInteractions(setOf("plain", "😀", "also plain"), restrictReactions = true),
            flags = MessageFlags(8),
            idempotencyKey = "",
            nonce = "n".repeat(65),
        )
        assertFields(
            MessagingValidator.validate(request, limits),
            "masquerade.name", "masquerade.avatarUrl", "masquerade.colour",
            "interactions.reactionOptions", "interactions.reactionOptions[0]",
            "interactions.reactionOptions[2]", "flags", "idempotencyKey", "nonce",
        )
        assertFields(
            MessagingValidator.validate(
                send(interactions = MessageInteractions(emptySet(), true), flags = MessageFlags(6)), limits
            ),
            "interactions.restrictReactions", "flags",
        )
    }

    @Test
    fun editRequiresAChangeRejectsEmptyContentAndCapsEmbedsAtTen() {
        assertFields(MessagingValidator.validate(EditMessageRequest(), limits), "request")
        assertFields(MessagingValidator.validate(EditMessageRequest(content = ""), limits), "content")
        assertValid(MessagingValidator.validate(EditMessageRequest(embeds = emptyList()), limits))
        val generous = limits.copy(maximumEmbeds = 20, maximumMessageBytes = 10_000)
        assertValid(MessagingValidator.validate(EditMessageRequest(embeds = List(10) { SendableEmbed() }), generous))
        assertFields(
            MessagingValidator.validate(EditMessageRequest(embeds = List(11) { SendableEmbed() }), generous),
            "embeds",
        )
    }

    @Test
    fun emojiAndIdempotencyValidationCoversUnicodeCustomIdsAndControls() {
        listOf("😀", "©", "™️", id).forEach { assertValid(MessagingValidator.validateEmoji(it), it) }
        listOf("", "plain", "😀 emoji", "\u0000😀", "😀".repeat(65)).forEach {
            assertFields(MessagingValidator.validateEmoji(it), "emoji")
        }
        listOf("x", "x".repeat(64), "key with spaces").forEach {
            assertValid(MessagingValidator.validateIdempotencyKey(it))
        }
        listOf("", "x".repeat(65), "bad\nkey").forEach {
            assertFields(MessagingValidator.validateIdempotencyKey(it), "idempotencyKey")
        }
    }

    @Test
    fun bulkDeleteEnforcesCountIdsAndUniqueness() {
        assertFields(MessagingValidator.validateBulkDelete(emptyList()), "messageIds")
        assertValid(MessagingValidator.validateBulkDelete(listOf(id)))
        assertFields(
            MessagingValidator.validateBulkDelete(listOf("bad", "bad")),
            "messageIds[0]",
            "messageIds[1]",
            "messageIds"
        )
        assertFields(MessagingValidator.validateBulkDelete(List(101) { id }), "messageIds", "messageIds")
    }

    @Test
    fun attachmentMetadataHonorsSafetyMediaTypeAndSizeBoundaries() {
        assertFields(MessagingValidator.validateAttachment(source("a", "text/plain", 0), limits), "sizeBytes")
        assertValid(MessagingValidator.validateAttachment(source("a".repeat(255), "a/b", 10), limits))
        assertFields(
            MessagingValidator.validateAttachment(source("../bad", "text plain", -1), limits),
            "filename", "contentType", "sizeBytes",
        )
        assertFields(
            MessagingValidator.validateAttachment(source("a".repeat(256), "a".repeat(128) + "/b", 11), limits),
            "filename", "contentType", "sizeBytes",
        )
    }

    private fun send(
        content: String? = "ok",
        attachmentIds: List<String> = emptyList(),
        replies: List<ReplyIntent> = emptyList(),
        embeds: List<SendableEmbed> = emptyList(),
        masquerade: MessageMasquerade? = null,
        interactions: MessageInteractions? = null,
        flags: MessageFlags = MessageFlags(),
        idempotencyKey: String = "key",
        nonce: String? = null,
    ) = SendMessageRequest(
        id,
        content,
        attachmentIds,
        replies,
        embeds,
        masquerade,
        interactions,
        flags,
        idempotencyKey,
        nonce
    )

    private fun source(name: String, type: String, size: Long) = object : AttachmentUploadSource {
        override val filename = name
        override val contentType = type
        override val sizeBytes = size
        override suspend fun readChunk(maxBytes: Int): ByteArray? = null
        override suspend fun close() = Unit
    }

    private fun assertValid(issues: List<MessagingValidationIssue>, context: String = "") {
        assertTrue(issues.isEmpty(), "$context: $issues")
    }

    private fun assertFields(issues: List<MessagingValidationIssue>, vararg fields: String) {
        assertEquals(fields.toList(), issues.map(MessagingValidationIssue::field), issues.toString())
    }
}
