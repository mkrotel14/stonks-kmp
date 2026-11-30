package com.rdxlabs.stonks.feature.messaging.data.mapper

import com.rdxlabs.stonks.feature.messaging.data.dto.BulkDeleteMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.EditMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageInteractionsDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageMasqueradeDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageReplyIntentDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageSortDto
import com.rdxlabs.stonks.feature.messaging.data.dto.QueryMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.RemoveReactionRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SearchMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SendMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SendableMessageEmbedDto
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageInteractions
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageMasquerade
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSort
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.ReplyIntent
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.SendableEmbed

internal object MessageRequestMapper {
    fun query(request: MessageQuery): QueryMessagesRequestDto = when (request) {
        is MessageQuery.History -> QueryMessagesRequestDto(
            limit = request.limit.toLong(),
            before = request.beforeMessageId,
            after = request.afterMessageId,
            sort = request.sort.toDto(),
            includeUsers = true,
        )

        is MessageQuery.Nearby -> QueryMessagesRequestDto(
            limit = request.limit.toLong(),
            nearby = request.messageId,
            includeUsers = true,
        )
    }

    fun search(request: MessageSearchRequest): SearchMessagesRequestDto = SearchMessagesRequestDto(
        query = request.query,
        pinned = request.pinnedOnly,
        limit = request.limit.toLong(),
        before = request.beforeMessageId,
        after = request.afterMessageId,
        sort = request.sort.toDto(),
        includeUsers = true,
    )

    fun send(request: SendMessageRequest): SendMessageRequestDto = SendMessageRequestDto(
        nonce = request.nonce,
        content = request.content,
        attachments = request.attachmentIds.takeUnless(List<String>::isEmpty),
        replies = request.replies.map(ReplyIntent::toDto).takeUnless(List<MessageReplyIntentDto>::isEmpty),
        embeds = request.embeds.map(SendableEmbed::toDto).takeUnless(List<SendableMessageEmbedDto>::isEmpty),
        masquerade = request.masquerade?.toDto(),
        interactions = request.interactions?.toDto(),
        flags = request.flags.rawBits,
    )

    fun edit(request: EditMessageRequest): EditMessageRequestDto = EditMessageRequestDto(
        content = request.content,
        embeds = request.embeds?.map(SendableEmbed::toDto),
    )

    fun bulkDelete(messageIds: List<String>): BulkDeleteMessagesRequestDto =
        BulkDeleteMessagesRequestDto(ids = messageIds)

    fun removeReaction(removal: ReactionRemoval): RemoveReactionRequestDto = when (removal) {
        ReactionRemoval.CurrentUser -> RemoveReactionRequestDto()
        is ReactionRemoval.User -> RemoveReactionRequestDto(userId = removal.userId)
        ReactionRemoval.AllUsers -> RemoveReactionRequestDto(removeAll = true)
    }
}

private fun MessageSort.toDto(): MessageSortDto = when (this) {
    MessageSort.RELEVANCE -> MessageSortDto.Relevance
    MessageSort.LATEST -> MessageSortDto.Latest
    MessageSort.OLDEST -> MessageSortDto.Oldest
}

private fun ReplyIntent.toDto(): MessageReplyIntentDto = MessageReplyIntentDto(
    id = messageId,
    mention = mentionAuthor,
    failIfNotExists = failIfNotExists,
)

private fun SendableEmbed.toDto(): SendableMessageEmbedDto = SendableMessageEmbedDto(
    iconUrl = iconUrl,
    url = url,
    title = title,
    description = description,
    media = mediaFileId,
    colour = colour,
)

private fun MessageMasquerade.toDto(): MessageMasqueradeDto = MessageMasqueradeDto(
    name = name,
    avatar = avatarUrl,
    colour = colour,
)

private fun MessageInteractions.toDto(): MessageInteractionsDto = MessageInteractionsDto(
    reactions = reactionOptions.toList(),
    restrictReactions = restrictReactions,
)
