@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class ServerDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val name: String,
    val description: String? = null,
    val icon: FileReferenceDto? = null,
    val banner: FileReferenceDto? = null,
    @SerialName("system_messages") @JsonNames("systemMessages")
    val systemMessages: Map<String, String>? = null,
    val owner: String,
    val channels: List<String> = emptyList(),
    val categories: List<CategoryDto>? = emptyList(),
    @SerialName("default_permissions") @JsonNames("defaultPermissions") val defaultPermissions: Long = 0,
    val roles: Map<String, RoleDto> = emptyMap(),
)
