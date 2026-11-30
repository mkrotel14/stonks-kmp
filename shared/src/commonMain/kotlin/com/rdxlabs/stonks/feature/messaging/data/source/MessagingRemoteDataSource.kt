package com.rdxlabs.stonks.feature.messaging.data.source

import com.rdxlabs.stonks.feature.messaging.data.dto.EditMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessagePageDto
import com.rdxlabs.stonks.feature.messaging.data.dto.MessageUploadResponseDto
import com.rdxlabs.stonks.feature.messaging.data.dto.QueryMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.RemoveReactionRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SearchMessagesRequestDto
import com.rdxlabs.stonks.feature.messaging.data.dto.SendMessageRequestDto
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadProgress
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource

internal interface MessagingRemoteDataSource {
    suspend fun fetchMessages(
        apiUrl: String,
        token: String,
        channelId: String,
        query: QueryMessagesRequestDto,
    ): MessagePageDto

    suspend fun fetchMessage(apiUrl: String, token: String, channelId: String, messageId: String): MessageDto

    suspend fun searchMessages(
        apiUrl: String,
        token: String,
        channelId: String,
        request: SearchMessagesRequestDto,
    ): MessagePageDto

    suspend fun sendMessage(
        apiUrl: String,
        token: String,
        channelId: String,
        idempotencyKey: String,
        request: SendMessageRequestDto,
    ): MessageDto

    suspend fun editMessage(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        request: EditMessageRequestDto,
    ): MessageDto

    suspend fun deleteMessage(apiUrl: String, token: String, channelId: String, messageId: String)
    suspend fun deleteMessages(apiUrl: String, token: String, channelId: String, messageIds: List<String>)
    suspend fun setPinned(apiUrl: String, token: String, channelId: String, messageId: String, pinned: Boolean)
    suspend fun acknowledge(apiUrl: String, token: String, channelId: String, messageId: String)
    suspend fun addReaction(apiUrl: String, token: String, channelId: String, messageId: String, emoji: String)

    suspend fun removeReaction(
        apiUrl: String,
        token: String,
        channelId: String,
        messageId: String,
        emoji: String,
        request: RemoveReactionRequestDto,
    )

    suspend fun clearReactions(apiUrl: String, token: String, channelId: String, messageId: String)

    suspend fun uploadAttachment(
        autumnUrl: String,
        token: String,
        source: AttachmentUploadSource,
        maximumBytes: Long,
        onProgress: (AttachmentUploadProgress) -> Unit,
    ): MessageUploadResponseDto
}
