package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CreateChannelRequestDto(
    @SerialName("type") val type: String,
    val name: String,
    val description: String? = null,
    val nsfw: Boolean? = null,
)
