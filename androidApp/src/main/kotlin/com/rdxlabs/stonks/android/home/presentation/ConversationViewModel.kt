package com.rdxlabs.stonks.android.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.android.home.model.MediaUrls
import com.rdxlabs.stonks.android.home.model.UiAttachment
import com.rdxlabs.stonks.android.home.model.UiChatMessage
import com.rdxlabs.stonks.android.home.model.UiEmbed
import com.rdxlabs.stonks.android.home.model.UiReaction
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.UnreadId
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageAttachment
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageEmbed
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageValueChange
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagingGatewayMutation
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.ReplyIntent
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository
import com.rdxlabs.stonks.feature.permission.domain.model.Permission
import com.rdxlabs.stonks.feature.permission.domain.model.PermissionDecision
import com.rdxlabs.stonks.feature.permission.domain.service.PermissionEngine
import com.rdxlabs.stonks.feature.permission.domain.usecase.CheckChannelPermissionsUseCase
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConversationUiState(
    val loading: Boolean = true,
    val errorMessage: String? = null,
    val messages: List<UiChatMessage> = emptyList(),
    val canManageMessages: Boolean = false,
    val endOfHistory: Boolean = false,
    val firstUnreadMessageId: String? = null,
)

/** Live message timeline for one channel or DM, backed by the messaging API. */
class ConversationViewModel(
    private val deployment: Deployment,
    private val channelId: String,
    private val currentUserId: String,
    private val messagingRepository: MessagingRepository,
    private val gatewayRepository: GatewayRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ConversationUiState())
    val state: StateFlow<ConversationUiState> = mutableState.asStateFlow()

    private val checkChannelPermissions = CheckChannelPermissionsUseCase(PermissionEngine())

    init {
        viewModelScope.launch { loadHistory() }
        viewModelScope.launch { observeGateway() }
        viewModelScope.launch { observePermissions() }
    }

    private suspend fun observePermissions() {
        gatewayRepository.snapshot.collect { snapshot ->
            val canManage = snapshot != null &&
                checkChannelPermissions(snapshot, channelId, Permission.MANAGE_MESSAGES) is PermissionDecision.Allowed
            val lastReadId = snapshot
                ?.unreads
                ?.get(UnreadId(channelId, currentUserId))
                ?.lastMessageId
            mutableState.update {
                it.copy(
                    canManageMessages = canManage,
                    firstUnreadMessageId = computeFirstUnread(lastReadId, it.messages),
                )
            }
        }
    }

    /** First loaded message after the read marker, ignoring own messages. */
    private fun computeFirstUnread(lastReadId: String?, messages: List<UiChatMessage>): String? {
        if (messages.isEmpty()) return null
        val lastReadIndex = messages.indexOfFirst { it.id == lastReadId }
        return messages
            .drop(if (lastReadIndex >= 0) lastReadIndex + 1 else 0)
            .firstOrNull { !it.mine }
            ?.id
    }

    private suspend fun loadHistory() {
        when (val result = messagingRepository.fetchMessages(
            deployment,
            channelId,
            MessageQuery.History(),
        )) {
            is OperationResult.Success -> mutableState.update {
                it.copy(
                    loading = false,
                    messages = resolveReplies(
                        result.value.messages
                            .sortedBy { message -> message.id }
                            .map(::toUiMessage),
                    ),
                    endOfHistory = result.value.messages.size < MessageQuery.DEFAULT_LIMIT,
                )
            }

            is OperationResult.Failure -> mutableState.update {
                it.copy(loading = false, errorMessage = "Could not load messages.")
            }
        }
    }

    private var loadingOlder = false

    /** Fetches the page before the oldest loaded message and prepends it. */
    fun loadOlder() {
        val oldest = mutableState.value.messages.firstOrNull() ?: return
        if (loadingOlder || mutableState.value.endOfHistory) return
        loadingOlder = true
        viewModelScope.launch {
            try {
                val result = messagingRepository.fetchMessages(
                    deployment,
                    channelId,
                    MessageQuery.History(beforeMessageId = oldest.id),
                )
                if (result is OperationResult.Success) {
                    val page = result.value.messages
                    mutableState.update { current ->
                        val fresh = page
                            .sortedBy { message -> message.id }
                            .map(::toUiMessage)
                            .filterNot { incoming -> current.messages.any { it.id == incoming.id } }
                        current.copy(
                            messages = resolveReplies(fresh + current.messages),
                            endOfHistory = page.size < MessageQuery.DEFAULT_LIMIT,
                        )
                    }
                }
            } finally {
                loadingOlder = false
            }
        }
    }

    private suspend fun observeGateway() {
        gatewayRepository.messagingEvents.collect { mutation ->
            if (mutation.channelId != channelId) return@collect
            when (mutation) {
                is MessagingGatewayMutation.Created -> mutableState.update { current ->
                    if (current.messages.any { it.id == mutation.message.id }) {
                        current
                    } else {
                        current.copy(messages = resolveReplies(current.messages + toUiMessage(mutation.message)))
                    }
                }

                is MessagingGatewayMutation.Deleted -> mutableState.update { current ->
                    current.copy(messages = current.messages.filterNot { it.id == mutation.messageId })
                }

                is MessagingGatewayMutation.Updated -> {
                    val patch = mutation.patch
                    mutableState.update { current ->
                        current.copy(
                            messages = current.messages.map { message ->
                                if (message.id != mutation.messageId) {
                                    message
                                } else {
                                    message.copy(
                                        text = (patch.content as? MessageValueChange.Set)?.value
                                            ?: message.text,
                                        pinned = (patch.pinned as? MessageValueChange.Set)?.value
                                            ?: message.pinned,
                                        reactions = (patch.reactions as? MessageValueChange.Set)
                                            ?.value?.map(::toUiReaction)
                                            ?: message.reactions,
                                        embeds = (patch.embeds as? MessageValueChange.Set)
                                            ?.value?.mapNotNull(::toUiEmbed)
                                            ?: message.embeds,
                                    )
                                }
                            },
                        )
                    }
                }

                is MessagingGatewayMutation.ReactionAdded -> mutateReactions(mutation.messageId) { reactions ->
                    val existing = reactions.firstOrNull { it.emoji == mutation.emoji }
                    if (existing == null) {
                        reactions + UiReaction(
                            emoji = mutation.emoji,
                            count = 1,
                            mine = mutation.userId == currentUserId,
                        )
                    } else {
                        reactions.map {
                            if (it.emoji == mutation.emoji) {
                                it.copy(
                                    count = it.count + 1,
                                    mine = it.mine || mutation.userId == currentUserId,
                                )
                            } else {
                                it
                            }
                        }
                    }
                }

                is MessagingGatewayMutation.ReactionRemoved -> mutateReactions(mutation.messageId) { reactions ->
                    reactions.mapNotNull {
                        if (it.emoji == mutation.emoji) {
                            val next = it.copy(
                                count = it.count - 1,
                                mine = it.mine && mutation.userId != currentUserId,
                            )
                            next.takeIf { updated -> updated.count > 0 }
                        } else {
                            it
                        }
                    }
                }

                is MessagingGatewayMutation.ReactionRemovedAll -> mutateReactions(mutation.messageId) { reactions ->
                    reactions.filterNot { it.emoji == mutation.emoji }
                }

                is MessagingGatewayMutation.ReactionsCleared -> mutateReactions(mutation.messageId) { emptyList() }

                else -> Unit
            }
        }
    }

    private fun mutateReactions(
        messageId: String,
        update: (List<UiReaction>) -> List<UiReaction>,
    ) {
        mutableState.update { current ->
            current.copy(
                messages = current.messages.map { message ->
                    if (message.id == messageId) {
                        message.copy(reactions = update(message.reactions))
                    } else {
                        message
                    }
                },
            )
        }
    }

    fun send(text: String, replyToId: String? = null) {
        val content = text.trim()
        if (content.isEmpty()) return
        viewModelScope.launch {
            val result = messagingRepository.sendMessage(
                deployment,
                SendMessageRequest(
                    channelId = channelId,
                    content = content,
                    replies = replyToId?.let { listOf(ReplyIntent(messageId = it)) } ?: emptyList(),
                    idempotencyKey = UUID.randomUUID().toString(),
                    nonce = content.take(64),
                ),
            )
            if (result is OperationResult.Success) {
                mutableState.update { current ->
                    if (current.messages.any { it.id == result.value.id }) {
                        current
                    } else {
                        current.copy(messages = resolveReplies(current.messages + toUiMessage(result.value)))
                    }
                }
            }
        }
    }

    fun delete(messageId: String) {
        viewModelScope.launch {
            val result = messagingRepository.deleteMessage(deployment, channelId, messageId)
            if (result is OperationResult.Success) {
                mutableState.update { current ->
                    current.copy(messages = current.messages.filterNot { it.id == messageId })
                }
            }
        }
    }

    fun togglePin(messageId: String, pinned: Boolean) {
        viewModelScope.launch {
            val result = messagingRepository.setPinned(deployment, channelId, messageId, pinned)
            if (result is OperationResult.Success) {
                mutableState.update { current ->
                    current.copy(
                        messages = current.messages.map { message ->
                            if (message.id == messageId) message.copy(pinned = pinned) else message
                        },
                    )
                }
            }
        }
    }

    fun react(messageId: String, emoji: String) {
        viewModelScope.launch {
            messagingRepository.addReaction(deployment, channelId, messageId, emoji)
        }
    }

    fun toggleReaction(messageId: String, emoji: String, currentlyMine: Boolean) {
        viewModelScope.launch {
            if (currentlyMine) {
                messagingRepository.removeReaction(deployment, channelId, messageId, emoji)
            } else {
                messagingRepository.addReaction(deployment, channelId, messageId, emoji)
            }
        }
    }

    /** Marks the conversation unread from [messageId] on by acking the message before it. */
    fun markUnread(messageId: String) {
        val messages = mutableState.value.messages
        val index = messages.indexOfFirst { it.id == messageId }
        val previous = messages.getOrNull(index - 1) ?: return
        viewModelScope.launch {
            messagingRepository.acknowledge(deployment, channelId, previous.id)
        }
    }

    private fun resolveReplies(messages: List<UiChatMessage>): List<UiChatMessage> {
        val byId = messages.associateBy { it.id }
        return messages.map { message ->
            val target = message.replyToId?.let { byId[it] }
            message.copy(
                replyToAuthor = target?.authorName,
                replyToSnippet = target?.text?.take(80),
            )
        }
    }

    fun edit(messageId: String, text: String) {
        val content = text.trim()
        if (content.isEmpty()) return
        viewModelScope.launch {
            val result = messagingRepository.editMessage(
                deployment,
                channelId,
                messageId,
                EditMessageRequest(content = content),
            )
            if (result is OperationResult.Success) {
                mutableState.update { current ->
                    current.copy(
                        messages = current.messages.map { message ->
                            if (message.id == messageId) message.copy(text = content) else message
                        },
                    )
                }
            }
        }
    }

    private fun toUiMessage(message: Message): UiChatMessage {
        val authorName = message.author.memberNickname
            ?: message.author.displayName
            ?: message.author.username
        val autumn = deployment.endpoints.autumn
        val timestampMs = ulidTimestampMs(message.id) ?: 0L
        return UiChatMessage(
            id = message.id,
            authorId = message.author.id,
            authorName = authorName,
            pronouns = message.author.pronouns,
            text = message.content ?: message.system?.let { "System event" } ?: "",
            timestampLabel = formatTimestamp(timestampMs),
            timestampMs = timestampMs,
            mine = message.author.id == currentUserId,
            pinned = message.pinned,
            replyToId = message.replyIds.firstOrNull(),
            reactions = message.reactions.map(::toUiReaction),
            authorAvatarUrl = MediaUrls.avatarById(
                deployment,
                message.author.id,
                message.author.memberAvatarFileId ?: message.author.avatarFileId,
            ),
            attachments = message.attachments
                .filter { !it.deleted }
                .map { attachment ->
                    val metadata = attachment.metadata
                    UiAttachment(
                        url = attachment.url
                            ?: autumn?.let { base -> "$base/${attachment.tag}/${attachment.id}" }
                                .orEmpty(),
                        filename = attachment.filename,
                        contentType = attachment.contentType,
                        image = metadata is MessageAttachment.Metadata.Image ||
                            attachment.contentType.startsWith("image/"),
                        video = metadata is MessageAttachment.Metadata.Video ||
                            attachment.contentType.startsWith("video/"),
                        width = when (metadata) {
                            is MessageAttachment.Metadata.Image -> metadata.width
                            is MessageAttachment.Metadata.Video -> metadata.width
                            else -> null
                        },
                        height = when (metadata) {
                            is MessageAttachment.Metadata.Image -> metadata.height
                            is MessageAttachment.Metadata.Video -> metadata.height
                            else -> null
                        },
                        audio = attachment.contentType.startsWith("audio/"),
                        sizeBytes = attachment.sizeBytes,
                    )
                },
            embeds = message.embeds.mapNotNull(::toUiEmbed),
        )
    }

    private fun toUiReaction(reaction: com.rdxlabs.stonks.feature.messaging.domain.model.MessageReaction) =
        UiReaction(
            emoji = reaction.emoji,
            count = reaction.userIds.size,
            mine = currentUserId in reaction.userIds,
        )

    private fun toUiEmbed(embed: MessageEmbed): UiEmbed? =        when (embed) {
            is MessageEmbed.Website -> UiEmbed(
                url = embed.url ?: embed.originalUrl,
                siteName = embed.siteName,
                title = embed.title,
                description = embed.description,
                imageUrl = embed.image?.url,
                videoUrl = embed.video?.url,
                youTubeId = (embed.special as? MessageEmbed.Special.YouTube)?.id,
            )

            else -> null
        }

    private fun formatTimestamp(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val date = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val today = LocalDate.now()
        val time = TIME_FORMAT.format(Instant.ofEpochMilli(timestampMs))
        return when (date) {
            today -> time
            today.minusDays(1) -> "Yesterday at $time"
            else -> "${DATE_FORMAT.format(Instant.ofEpochMilli(timestampMs))} at $time"
        }
    }

    private fun ulidTimestampMs(id: String): Long? {
        if (id.length < 10) return null
        val alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        var value = 0L
        for (index in 0 until 10) {
            val digit = alphabet.indexOf(id[index].uppercaseChar())
            if (digit < 0) return null
            value = value * 32 + digit
        }
        return value
    }

    private companion object {
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter
            .ofPattern("HH:mm")
            .withZone(ZoneId.systemDefault())
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter
            .ofPattern("d MMMM", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
    }
}
