package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class PermissionRequestDto(
    val permissions: PermissionValueDto,
)
