package com.rdxlabs.stonks.feature.deployment.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.data.dto.DeploymentConfigurationDto
import com.rdxlabs.stonks.feature.deployment.data.mapper.DeploymentConfigurationMapper
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode

internal class KtorDeploymentRemoteDataSource(
    private val client: HttpClient,
    private val userAgent: String,
) : DeploymentRemoteDataSource {
    override suspend fun discover(address: String): OperationResult<Deployment> {
        val parsed = try {
            DeploymentAddressParser.parse(address)
        } catch (error: DataException) {
            return OperationResult.Failure(error.error)
        }

        var lastError = unavailable("No compatible API could be reached.")
        for (candidate in parsed.apiCandidates) {
            val result = request(candidate, parsed)
            if (result is OperationResult.Success) return result
            lastError = (result as OperationResult.Failure).error
        }
        return OperationResult.Failure(lastError)
    }

    private suspend fun request(
        candidate: String,
        address: ParsedDeploymentAddress,
    ): OperationResult<Deployment> = try {
        val response = client.get(candidate) {
            header(HttpHeaders.UserAgent, userAgent)
        }
        if (response.status.value !in 200..299) {
            OperationResult.Failure(statusError(response.status))
        } else {
            val dto = response.body<DeploymentConfigurationDto>()
            OperationResult.Success(DeploymentConfigurationMapper.toDomain(address, candidate, dto))
        }
    } catch (error: DataException) {
        OperationResult.Failure(error.error)
    } catch (_: Throwable) {
        OperationResult.Failure(unavailable("The deployment could not be reached."))
    }

    private fun statusError(status: HttpStatusCode): AppError = when {
        status == HttpStatusCode.NotFound -> AppError(
            AppErrorCode.NOT_FOUND,
            "The deployment could not be verified.",
            retryable = false,
        )
        status.value in 400..499 && status != HttpStatusCode.TooManyRequests -> AppError(
            AppErrorCode.INVALID_INPUT,
            "The deployment could not be verified.",
            retryable = false,
        )
        status == HttpStatusCode.TooManyRequests -> AppError(
            AppErrorCode.RATE_LIMITED,
            "The deployment is temporarily rate limited.",
            retryable = true,
        )
        else -> unavailable("The deployment could not be verified.")
    }

    private fun unavailable(message: String): AppError = AppError(
        AppErrorCode.NETWORK_UNAVAILABLE,
        message,
        retryable = true,
    )
}
