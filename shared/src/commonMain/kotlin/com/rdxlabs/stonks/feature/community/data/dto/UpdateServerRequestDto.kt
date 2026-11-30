package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class UpdateServerRequestDto(
    val name: String? = null,
    val description: String? = null,
    val icon: String? = null,
    val banner: String? = null,
    val categories: List<CategoryDto>? = null,
    @SerialName("system_messages") val systemMessages: Map<String, String>? = null,
    val owner: String? = null,
    val discoverable: Boolean? = null,
    val analytics: Boolean? = null,
    val remove: List<String> = emptyList(),
)
