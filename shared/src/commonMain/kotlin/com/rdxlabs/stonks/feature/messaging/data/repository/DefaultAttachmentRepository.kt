package com.rdxlabs.stonks.feature.messaging.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.messaging.data.source.MessagingRemoteDataSource
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadProgress
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadResult
import com.rdxlabs.stonks.feature.messaging.domain.model.AttachmentUploadSource
import com.rdxlabs.stonks.feature.messaging.domain.repository.AttachmentRepository
import com.rdxlabs.stonks.feature.messaging.domain.validation.MessagingLimits
import com.rdxlabs.stonks.feature.messaging.domain.validation.MessagingValidationIssue
import com.rdxlabs.stonks.feature.messaging.domain.validation.MessagingValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal class DefaultAttachmentRepository(
    private val remoteDataSource: MessagingRemoteDataSource,
    private val sessionStore: SecureSessionStore,
    private val limits: (Deployment) -> MessagingLimits = ::messagingLimits,
) : AttachmentRepository {
    override suspend fun uploadMessageAttachment(
        deployment: Deployment,
        source: AttachmentUploadSource,
        onProgress: (AttachmentUploadProgress) -> Unit,
    ): OperationResult<AttachmentUploadResult> = operation {
        var primaryFailure: Throwable? = null
        try {
            val messagingLimits = limits(deployment)
            validate(MessagingValidator.validateAttachment(source, messagingLimits))
            val maximumBytes = messagingLimits.maximumAttachmentBytes
                ?: throw DataException(unsupportedAttachments())
            val autumnUrl = deployment.endpoints.autumn
                ?: throw DataException(unsupportedAttachments())
            authenticated(deployment) { token ->
                val response = remoteDataSource.uploadAttachment(
                    autumnUrl = autumnUrl,
                    token = token,
                    source = source,
                    maximumBytes = maximumBytes,
                    onProgress = onProgress,
                )
                AttachmentUploadResult(
                    attachmentId = response.id,
                    filename = source.filename,
                    contentType = source.contentType,
                    sizeBytes = source.sizeBytes,
                )
            }
        } catch (error: Throwable) {
            primaryFailure = error
            throw error
        } finally {
            try {
                withContext(NonCancellable) { source.close() }
            } catch (closeError: Throwable) {
                if (primaryFailure == null) throw closeError
            }
        }
    }

    private suspend fun <T> authenticated(deployment: Deployment, block: suspend (token: String) -> T): T {
        val deploymentKey = deployment.endpoints.api
        val credential = try {
            sessionStore.read(deploymentKey)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            throw DataException(storageFailure())
        } ?: throw DataException(expiredSession())

        return try {
            block(credential.token)
        } catch (error: DataException) {
            if (error.error.code == AppErrorCode.UNAUTHORIZED) {
                try {
                    sessionStore.remove(deploymentKey)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Throwable) {
                    throw DataException(storageFailure())
                }
            }
            throw error
        }
    }

    private fun validate(issues: List<MessagingValidationIssue>) {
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
        OperationResult.Failure(AppError(AppErrorCode.UNKNOWN, "The attachment upload could not be completed.", false))
    }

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

    private fun unsupportedAttachments(): AppError = AppError(
        AppErrorCode.INCOMPATIBLE_SERVER,
        "This deployment does not provide attachment uploads.",
        retryable = false,
    )

    private fun invalidResponse(): AppError = AppError(
        AppErrorCode.SERVER_FAILURE,
        "The server returned an invalid attachment response.",
        retryable = false,
    )
}
