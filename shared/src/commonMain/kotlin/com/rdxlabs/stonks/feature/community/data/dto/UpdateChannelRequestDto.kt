package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UpdateChannelRequestDto(
    val name: String? = null,
    val description: String? = null,
    val icon: String? = null,
    val slowmode: Long? = null,
    val nsfw: Boolean? = null,
    val remove: List<String> = emptyList(),
)
