package com.rdxlabs.stonks.feature.deployment.data.mapper

import com.rdxlabs.stonks.feature.deployment.data.dto.StoredCaptchaConfigurationDto
import com.rdxlabs.stonks.feature.deployment.data.dto.StoredDeploymentCapabilitiesDto
import com.rdxlabs.stonks.feature.deployment.data.dto.StoredDeploymentDto
import com.rdxlabs.stonks.feature.deployment.data.dto.StoredDeploymentEndpointsDto
import com.rdxlabs.stonks.feature.deployment.domain.model.CaptchaConfiguration
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentCapabilities
import com.rdxlabs.stonks.feature.deployment.domain.model.DeploymentEndpoints

internal object StoredDeploymentMapper {
    fun toDto(deployment: Deployment): StoredDeploymentDto = StoredDeploymentDto(
        url = deployment.url,
        displayName = deployment.displayName,
        official = deployment.official,
        apiVersion = deployment.apiVersion,
        capabilities = StoredDeploymentCapabilitiesDto(
            emailVerification = deployment.capabilities.emailVerification,
            inviteOnly = deployment.capabilities.inviteOnly,
            captcha = StoredCaptchaConfigurationDto(
                enabled = deployment.capabilities.captcha.enabled,
                siteKey = deployment.capabilities.captcha.siteKey,
            ),
            attachmentSizeLimit = deployment.capabilities.attachmentSizeLimit,
        ),
        endpoints = StoredDeploymentEndpointsDto(
            api = deployment.endpoints.api,
            websocket = deployment.endpoints.websocket,
            autumn = deployment.endpoints.autumn,
            january = deployment.endpoints.january,
            gifbox = deployment.endpoints.gifbox,
            livekitEnabled = deployment.endpoints.livekitEnabled,
        ),
    )

    fun toDomain(dto: StoredDeploymentDto): Deployment = Deployment(
        url = dto.url,
        displayName = dto.displayName,
        official = dto.official,
        apiVersion = dto.apiVersion,
        capabilities = DeploymentCapabilities(
            emailVerification = dto.capabilities.emailVerification,
            inviteOnly = dto.capabilities.inviteOnly,
            captcha = CaptchaConfiguration(
                enabled = dto.capabilities.captcha.enabled,
                siteKey = dto.capabilities.captcha.siteKey,
            ),
            attachmentSizeLimit = dto.capabilities.attachmentSizeLimit,
        ),
        endpoints = DeploymentEndpoints(
            api = dto.endpoints.api,
            websocket = dto.endpoints.websocket,
            autumn = dto.endpoints.autumn,
            january = dto.endpoints.january,
            gifbox = dto.endpoints.gifbox,
            livekitEnabled = dto.endpoints.livekitEnabled,
        ),
    ).also(DeploymentConfigurationMapper::validate)
}
