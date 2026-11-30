package com.rdxlabs.stonks.feature.deployment.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class LimitTierDto(
    @SerialName("file_upload_size_limits") val fileUploadSizeLimits: FileUploadLimitsDto? = null,
)
