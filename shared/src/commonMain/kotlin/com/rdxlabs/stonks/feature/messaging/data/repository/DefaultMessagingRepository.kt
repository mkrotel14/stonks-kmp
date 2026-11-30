package com.rdxlabs.stonks.feature.messaging.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.messaging.data.mapper.MessageRequestMapper
import com.rdxlabs.stonks.feature.messaging.data.mapper.MessageResponseMapper
import com.rdxlabs.stonks.feature.messaging.data.source.MessagingRemoteDataSource
import com.rdxlabs.stonks.feature.messaging.domain.model.EditMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.messaging.domain.model.MessagePage
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageQuery
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageSearchRequest
import com.rdxlabs.stonks.feature.messaging.domain.model.ReactionRemoval
import com.rdxlabs.stonks.feature.messaging.domain.model.SendMessageRequest
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository
import com.rdxlabs.stonks.feature.messaging.domain.validation.MessagingLimits
import com.rdxlabs.stonks.feature.messaging.domain.validation.MessagingValidationIssue
import com.rdxlabs.stonks.feature.messaging.domain.validation.MessagingValidator
import kotlinx.coroutines.CancellationException

internal class DefaultMessagingRepository(
    private val remoteDataSource: MessagingRemoteDataSource,
    private val sessionStore: SecureSessionStore,
    private val limits: (Deployment) -> MessagingLimits = ::messagingLimits,
) : MessagingRepository {
    override suspend fun fetchMessages(
        deployment: Deployment,
        channelId: String,
        query: MessageQuery,
    ): OperationResult<MessagePage> = operation {
        validate(MessagingValidator.validateId(channelId, "channelId"), MessagingValidator.validate(query))
        authenticated(deployment) { apiUrl, token ->
            MessageResponseMapper.page(
                remoteDataSource.fetchMessages(apiUrl, token, channelId, MessageRequestMapper.query(query)),
                query.limit,
            )
        }
    }

    override suspend fun fetchMessage(
        deployment: Deployment,
        channelId: String,
        messageId: String,
    ): OperationResult<Message> = operation {
        validateIds(channelId, messageId)
        authenticated(deployment) { apiUrl, token ->
            MessageResponseMapper.message(remoteDataSource.fetchMessage(apiUrl, token, channelId, messageId))
        }
    }

    override suspend fun searchMessages(
        deployment: Deployment,
        channelId: String,
        request: MessageSearchRequest,
    ): OperationResult<MessagePage> = operation {
        validate(MessagingValidator.validateId(channelId, "channelId"), MessagingValidator.validate(request))
        authenticated(deployment) { apiUrl, token ->
            MessageResponseMapper.page(
                remoteDataSource.searchMessages(apiUrl, token, channelId, MessageRequestMapper.search(request)),
                request.limit,
            )
        }
    }

    override suspend fun sendMessage(
        deployment: Deployment,
        request: SendMessageRequest,
    ): OperationResult<Message> = operation {
        validate(MessagingValidator.validate(request, limits(deployment)))
        authenticated(deployment) { apiUrl, token ->
            MessageResponseMapper.message(
                remoteDataSource.sendMessage(
                    apiUrl = apiUrl,
                    token = token,
                    channelId = request.channelId,
                    idempotencyKey = request.idempotencyKey,
                    request = MessageRequestMapper.send(request),
                ),
            )
        }
    }

    override suspend fun editMessage(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        request: EditMessageRequest,
    ): OperationResult<Message> = operation {
        validate(
            MessagingValidator.validateId(channelId, "channelId"),
            MessagingValidator.validateId(messageId, "messageId"),
            MessagingValidator.validate(request, limits(deployment)),
        )
        authenticated(deployment) { apiUrl, token ->
            MessageResponseMapper.message(
                remoteDataSource.editMessage(
                    apiUrl,
                    token,
                    channelId,
                    messageId,
                    MessageRequestMapper.edit(request),
                ),
            )
        }
    }

    override suspend fun deleteMessage(
        deployment: Deployment,
        channelId: String,
        messageId: String,
    ): OperationResult<Unit> = operation {
        validateIds(channelId, messageId)
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.deleteMessage(apiUrl, token, channelId, messageId)
        }
    }

    override suspend fun deleteMessages(
        deployment: Deployment,
        channelId: String,
        messageIds: List<String>,
    ): OperationResult<Unit> = operation {
        validate(
            MessagingValidator.validateId(channelId, "channelId"),
            MessagingValidator.validateBulkDelete(messageIds),
        )
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.deleteMessages(apiUrl, token, channelId, messageIds)
        }
    }

    override suspend fun setPinned(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        pinned: Boolean,
    ): OperationResult<Unit> = operation {
        validateIds(channelId, messageId)
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.setPinned(apiUrl, token, channelId, messageId, pinned)
        }
    }

    override suspend fun acknowledge(
        deployment: Deployment,
        channelId: String,
        messageId: String,
    ): OperationResult<Unit> = operation {
        validateIds(channelId, messageId)
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.acknowledge(apiUrl, token, channelId, messageId)
        }
    }

    override suspend fun addReaction(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        emoji: String,
    ): OperationResult<Unit> = operation {
        validateIdsAndEmoji(channelId, messageId, emoji)
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.addReaction(apiUrl, token, channelId, messageId, emoji)
        }
    }

    override suspend fun removeReaction(
        deployment: Deployment,
        channelId: String,
        messageId: String,
        emoji: String,
        removal: ReactionRemoval,
    ): OperationResult<Unit> = operation {
        validateIdsAndEmoji(channelId, messageId, emoji)
        if (removal is ReactionRemoval.User) {
            validate(MessagingValidator.validateId(removal.userId, "userId"))
        }
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.removeReaction(
                apiUrl,
                token,
                channelId,
                messageId,
                emoji,
                MessageRequestMapper.removeReaction(removal),
            )
        }
    }

    override suspend fun clearReactions(
        deployment: Deployment,
        channelId: String,
        messageId: String,
    ): OperationResult<Unit> = operation {
        validateIds(channelId, messageId)
        authenticated(deployment) { apiUrl, token ->
            remoteDataSource.clearReactions(apiUrl, token, channelId, messageId)
        }
    }

    private fun validateIds(channelId: String, messageId: String) {
        validate(
            MessagingValidator.validateId(channelId, "channelId"),
            MessagingValidator.validateId(messageId, "messageId"),
        )
    }

    private fun validateIdsAndEmoji(channelId: String, messageId: String, emoji: String) {
        validate(
            MessagingValidator.validateId(channelId, "channelId"),
            MessagingValidator.validateId(messageId, "messageId"),
            MessagingValidator.validateEmoji(emoji),
        )
    }

    private suspend fun <T> authenticated(
        deployment: Deployment,
        block: suspend (apiUrl: String, token: String) -> T,
    ): T {
        val credential = try {
            sessionStore.read(deployment.key)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(storageFailure())
        } ?: throw DataException(expiredSession())

        return try {
            block(deployment.endpoints.api, credential.token)
        } catch (error: DataException) {
            if (error.error.code == AppErrorCode.UNAUTHORIZED) removeUnauthorizedSession(deployment.key)
            throw error
        }
    }

    private suspend fun removeUnauthorizedSession(deploymentKey: String) {
        try {
            sessionStore.remove(deploymentKey)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(storageFailure())
        }
    }

    private fun validate(vararg issueGroups: List<MessagingValidationIssue>) {
        val issues = issueGroups.flatMap { it }
        if (issues.isNotEmpty()) {
            throw DataException(
                AppError(
                    AppErrorCode.INVALID_INPUT,
                    issues.joinToString(separator = "; ") { "${it.field} ${it.message}" },
                    retryable = false,
                ),
            )
        }
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        OperationResult.Failure(error.error)
    } catch (_: IllegalArgumentException) {
        OperationResult.Failure(invalidResponse())
    } catch (_: IllegalStateException) {
        OperationResult.Failure(invalidResponse())
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(
                AppErrorCode.UNKNOWN,
                "The messaging operation could not be completed.",
                false
            )
        )
    }
}

internal fun messagingLimits(deployment: Deployment): MessagingLimits = MessagingLimits(
    maximumMessageBytes = 2_000,
    maximumAttachments = 5,
    maximumEmbeds = 10,
    maximumReplies = 5,
    maximumReactionOptions = 20,
    maximumAttachmentBytes = deployment.capabilities.attachmentSizeLimit,
)

private val Deployment.key: String
    get() = endpoints.api

private fun expiredSession(): AppError = AppError(
    AppErrorCode.UNAUTHORIZED,
    "Your session expired. Log in again.",
    retryable = false,
)

private fun storageFailure(): AppError = AppError(
    AppErrorCode.STORAGE_FAILURE,
    "Could not access secure session storage.",
    retryable = true,
)

private fun invalidResponse(): AppError = AppError(
    AppErrorCode.SERVER_FAILURE,
    "The server returned an invalid messaging response.",
    retryable = false,
)
