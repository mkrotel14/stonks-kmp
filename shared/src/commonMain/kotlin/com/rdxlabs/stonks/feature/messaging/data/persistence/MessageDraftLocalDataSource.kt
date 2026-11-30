package com.rdxlabs.stonks.feature.messaging.data.persistence

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.messaging.data.dto.draft.StoredDraftAttachmentDto
import com.rdxlabs.stonks.feature.messaging.data.dto.draft.StoredMessageDraftDto
import com.rdxlabs.stonks.feature.messaging.data.dto.draft.StoredMessageDraftIndexDto
import com.rdxlabs.stonks.feature.messaging.data.dto.draft.StoredMessageDraftIndexEntryDto
import com.rdxlabs.stonks.feature.messaging.data.dto.draft.StoredReplyIntentDto
import com.rdxlabs.stonks.feature.messaging.domain.model.DraftAttachment
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraft
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraftKey
import com.rdxlabs.stonks.feature.messaging.domain.model.ReplyIntent
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json

internal class MessageDraftLocalDataSource(
    private val store: KeyValueStore,
    private val json: Json,
) {
    suspend fun load(key: MessageDraftKey): MessageDraft? {
        val encoded = store.read(MessageDraftStorageKeys.draft(key)) ?: return null
        return decodeDraft(encoded, key)
    }

    suspend fun save(draft: MessageDraft) {
        val currentIndex = loadIndex(draft.key.deploymentUrl, draft.key.userId)
        val updatedEntry = StoredMessageDraftIndexEntryDto(
            channelId = draft.key.channelId,
            updatedAt = draft.updatedAt,
        )
        val orderedEntries = (listOf(updatedEntry) + currentIndex.entries)
            .distinctBy(StoredMessageDraftIndexEntryDto::channelId)
            .sortedWith(compareByDescending(::recency))
        val retainedEntries = orderedEntries.take(MAX_RECORDS_PER_USER)
        val evictedEntries = orderedEntries.drop(MAX_RECORDS_PER_USER)

        store.write(
            MessageDraftStorageKeys.draft(draft.key),
            json.encodeToString(StoredMessageDraftDto.serializer(), draft.toStored()),
        )
        store.write(
            MessageDraftStorageKeys.index(draft.key.deploymentUrl, draft.key.userId),
            json.encodeToString(
                StoredMessageDraftIndexDto.serializer(),
                StoredMessageDraftIndexDto(entries = retainedEntries),
            ),
        )
        evictedEntries.forEach { entry ->
            store.remove(
                MessageDraftStorageKeys.draft(
                    MessageDraftKey(draft.key.deploymentUrl, draft.key.userId, entry.channelId),
                ),
            )
        }
    }

    suspend fun delete(key: MessageDraftKey) {
        val currentIndex = loadIndex(key.deploymentUrl, key.userId)
        store.remove(MessageDraftStorageKeys.draft(key))

        val remainingEntries = currentIndex.entries.filterNot { it.channelId == key.channelId }
        if (remainingEntries.isEmpty()) {
            store.remove(MessageDraftStorageKeys.index(key.deploymentUrl, key.userId))
        } else {
            store.write(
                MessageDraftStorageKeys.index(key.deploymentUrl, key.userId),
                json.encodeToString(
                    StoredMessageDraftIndexDto.serializer(),
                    StoredMessageDraftIndexDto(entries = remainingEntries),
                ),
            )
        }
    }

    suspend fun deleteAllForUser(deploymentUrl: String, userId: String) {
        val currentIndex = loadIndex(deploymentUrl, userId)
        currentIndex.entries.distinctBy(StoredMessageDraftIndexEntryDto::channelId).forEach { entry ->
            store.remove(MessageDraftStorageKeys.draft(MessageDraftKey(deploymentUrl, userId, entry.channelId)))
        }
        store.remove(MessageDraftStorageKeys.index(deploymentUrl, userId))
    }

    private suspend fun loadIndex(deploymentUrl: String, userId: String): StoredMessageDraftIndexDto {
        val encoded = store.read(MessageDraftStorageKeys.index(deploymentUrl, userId))
            ?: return StoredMessageDraftIndexDto()
        val index = json.decodeFromString(StoredMessageDraftIndexDto.serializer(), encoded)
        check(index.schemaVersion == StoredMessageDraftIndexDto.SCHEMA_VERSION) {
            "Unsupported message draft index schema version ${index.schemaVersion}."
        }
        return index
    }

    private fun decodeDraft(encoded: String, key: MessageDraftKey): MessageDraft {
        val stored = json.decodeFromString(StoredMessageDraftDto.serializer(), encoded)
        check(stored.schemaVersion == StoredMessageDraftDto.SCHEMA_VERSION) {
            "Unsupported message draft schema version ${stored.schemaVersion}."
        }
        return stored.toDomain(key)
    }

    private fun recency(entry: StoredMessageDraftIndexEntryDto): Long =
        runCatching { Instant.parse(entry.updatedAt).toEpochMilliseconds() }.getOrDefault(Long.MIN_VALUE)

    private fun MessageDraft.toStored(): StoredMessageDraftDto = StoredMessageDraftDto(
        draftVersion = version,
        content = content,
        replies = replies.map { reply ->
            StoredReplyIntentDto(
                messageId = reply.messageId,
                mentionAuthor = reply.mentionAuthor,
                failIfNotExists = reply.failIfNotExists,
            )
        },
        attachments = attachments.map { attachment ->
            StoredDraftAttachmentDto(
                filename = attachment.filename,
                contentType = attachment.contentType,
                sizeBytes = attachment.sizeBytes,
                uploadedAttachmentId = attachment.uploadedAttachmentId,
            )
        },
        updatedAt = updatedAt,
    )

    private fun StoredMessageDraftDto.toDomain(key: MessageDraftKey): MessageDraft = MessageDraft(
        key = key,
        version = draftVersion,
        content = content,
        replies = replies.map { reply ->
            ReplyIntent(
                messageId = reply.messageId,
                mentionAuthor = reply.mentionAuthor,
                failIfNotExists = reply.failIfNotExists,
            )
        },
        attachments = attachments.map { attachment ->
            DraftAttachment(
                localReference = "",
                filename = attachment.filename,
                contentType = attachment.contentType,
                sizeBytes = attachment.sizeBytes,
                uploadedAttachmentId = attachment.uploadedAttachmentId,
            )
        },
        updatedAt = updatedAt,
    )

    private companion object {
        const val MAX_RECORDS_PER_USER: Int = 100
    }
}

internal object MessageDraftStorageKeys {
    private const val PREFIX: String = "messaging.drafts.v1"

    fun draft(key: MessageDraftKey): String = buildString {
        append(PREFIX)
        append(".record.")
        append(key.deploymentUrl.storageKeyComponent())
        append('.')
        append(key.userId.storageKeyComponent())
        append('.')
        append(key.channelId.storageKeyComponent())
    }

    fun index(deploymentUrl: String, userId: String): String = buildString {
        append(PREFIX)
        append(".index.")
        append(deploymentUrl.storageKeyComponent())
        append('.')
        append(userId.storageKeyComponent())
    }

    private fun String.storageKeyComponent(): String = encodeToByteArray().joinToString(separator = "") { byte ->
        byte.toUByte().toString(radix = 16).padStart(2, '0')
    }
}
