package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class PermissionValueDto(
    val allow: Long,
    val deny: Long,
)
