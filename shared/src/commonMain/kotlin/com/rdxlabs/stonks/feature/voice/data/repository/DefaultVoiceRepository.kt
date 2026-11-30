package com.rdxlabs.stonks.feature.voice.data.repository

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.voice.data.source.VoiceRemoteDataSource
import com.rdxlabs.stonks.feature.voice.domain.model.VoiceJoinCredentials
import com.rdxlabs.stonks.feature.voice.domain.repository.VoiceRepository
import kotlinx.coroutines.CancellationException

internal class DefaultVoiceRepository(
    private val remoteDataSource: VoiceRemoteDataSource,
    private val sessionStore: SecureSessionStore,
) : VoiceRepository {
    override suspend fun joinChannel(
        deployment: Deployment,
        channelId: String,
    ): OperationResult<VoiceJoinCredentials> = operation {
        if (channelId.isBlank()) {
            throw DataException(
                AppError(AppErrorCode.INVALID_INPUT, "channelId must not be blank.", retryable = false),
            )
        }
        authenticated(deployment) { apiUrl, token ->
            val nodes = remoteDataSource.listVoiceNodes(apiUrl)
            val node = nodes.firstOrNull()
            val response = remoteDataSource.joinVoiceCall(apiUrl, token, channelId, node?.name)
            val serverUrl = response.url ?: node?.publicUrl ?: throw DataException(invalidResponse())
            VoiceJoinCredentials(
                channelId = channelId,
                token = response.token,
                serverUrl = normalizeServerUrl(serverUrl),
            )
        }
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
            if (error.error.code == AppErrorCode.UNAUTHORIZED) {
                try {
                    sessionStore.remove(deployment.key)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Throwable) {
                    throw DataException(storageFailure())
                }
            }
            throw error
        }
    }

    private suspend fun <T> operation(block: suspend () -> T): OperationResult<T> = try {
        OperationResult.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: DataException) {
        OperationResult.Failure(error.error)
    } catch (_: Throwable) {
        OperationResult.Failure(
            AppError(AppErrorCode.UNKNOWN, "The voice operation could not be completed.", retryable = false),
        )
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

    private fun invalidResponse(): AppError = AppError(
        AppErrorCode.SERVER_FAILURE,
        "The server returned an invalid voice response.",
        retryable = false,
    )
}

private val Deployment.key: String
    get() = endpoints.api

internal fun normalizeServerUrl(url: String): String = when {
    url.startsWith("https://") -> "wss://" + url.removePrefix("https://")
    url.startsWith("http://") -> "ws://" + url.removePrefix("http://")
    url.startsWith("wss://") || url.startsWith("ws://") -> url
    else -> "wss://$url"
}
