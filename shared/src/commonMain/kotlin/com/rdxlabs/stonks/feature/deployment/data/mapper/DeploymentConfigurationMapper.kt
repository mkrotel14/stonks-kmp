package com.rdxlabs.stonks.feature.deployment.data.mapper

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.deployment.data.dto.DeploymentConfigurationDto
import com.rdxlabs.stonks.feature.deployment.data.source.DeploymentAddressParser
import com.rdxlabs.stonks.feature.deployment.data.source.ParsedDeploymentAddress
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints

internal object DeploymentConfigurationMapper {
    private const val DEFAULT_ATTACHMENT_SIZE_LIMIT: Long = 20_000_000

    fun toDomain(
        address: ParsedDeploymentAddress,
        apiUrl: String,
        dto: DeploymentConfigurationDto,
    ): Deployment {
        val websocket = dto.ws ?: incompatibleServer()
        val apiVersion = dto.revolt ?: incompatibleServer()
        val official = DeploymentAddressParser.host(apiUrl) == "api.stoat.chat"
        val deployment = Deployment(
            url = if (official) DeploymentAddressParser.OFFICIAL_DEPLOYMENT else address.origin,
            displayName = if (official) "Official Stoat" else address.host,
            official = official,
            apiVersion = apiVersion,
            capabilities = DeploymentCapabilities(
                emailVerification = dto.features.email,
                inviteOnly = dto.features.inviteOnly,
                captcha = CaptchaConfiguration(
                    enabled = dto.features.captcha?.enabled ?: false,
                    siteKey = dto.features.captcha?.key,
                ),
                attachmentSizeLimit = attachmentLimit(dto),
            ),
            endpoints = DeploymentEndpoints(
                api = apiUrl.trimEnd('/'),
                websocket = websocket,
                autumn = dto.features.autumn?.url,
                january = dto.features.january?.url,
                gifbox = dto.features.gifbox?.url ?: if (official) {
                    "https://api.gifbox.me"
                } else {
                    "${address.origin}/gifbox"
                },
                livekitEnabled = dto.features.livekit?.enabled ?: false,
            ),
        )
        validate(deployment)
        return deployment
    }

    fun validate(deployment: Deployment) {
        val endpoints = deployment.endpoints
        val valid = DeploymentAddressParser.isHttpEndpoint(deployment.url) &&
            DeploymentAddressParser.isHttpEndpoint(endpoints.api) &&
            DeploymentAddressParser.isWebSocketEndpoint(endpoints.websocket) &&
            endpoints.autumn.isValidOptionalHttpEndpoint() &&
            endpoints.january.isValidOptionalHttpEndpoint() &&
            endpoints.gifbox.isValidOptionalHttpEndpoint()
        if (!valid) {
            throw DataException(
                AppError(
                    AppErrorCode.INCOMPATIBLE_SERVER,
                    "The deployment advertised invalid service endpoints.",
                    retryable = false,
                ),
            )
        }
    }

    fun resolvedGifboxUrl(deployment: Deployment): String {
        val configured = deployment.endpoints.gifbox?.trimEnd('/')
        val pointsToOfficial = configured == "https://api.gifbox.me" || configured == "https://gifbox.me"
        return if (!deployment.official && (configured == null || pointsToOfficial)) {
            "${deployment.url.trimEnd('/')}/gifbox"
        } else {
            configured ?: "https://api.gifbox.me"
        }
    }

    private fun attachmentLimit(dto: DeploymentConfigurationDto): Long {
        val tierLimits = listOfNotNull(
            dto.limits.newUser?.fileUploadSizeLimits?.attachments,
            dto.limits.default?.fileUploadSizeLimits?.attachments,
        )
        return tierLimits.minOrNull() ?: dto.limits.global?.bodyLimitSize ?: DEFAULT_ATTACHMENT_SIZE_LIMIT
    }

    private fun incompatibleServer(): Nothing = throw DataException(
        AppError(
            AppErrorCode.INCOMPATIBLE_SERVER,
            "The deployment is not a compatible server.",
            retryable = false,
        ),
    )
}

private fun String?.isValidOptionalHttpEndpoint(): Boolean =
    this == null || DeploymentAddressParser.isHttpEndpoint(this)
