package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class DefaultServerPermissionRequestDto(
    val permissions: Long,
)
