package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ServerDto(
    @SerialName("_id") val id: String,
    val name: String,
    val description: String? = null,
    val icon: FileReferenceDto? = null,
    val banner: FileReferenceDto? = null,
    val owner: String,
    val channels: List<String> = emptyList(),
    val categories: List<CategoryDto>? = emptyList(),
    @SerialName("default_permissions") val defaultPermissions: Long = 0,
    val roles: Map<String, RoleDto> = emptyMap(),
)
