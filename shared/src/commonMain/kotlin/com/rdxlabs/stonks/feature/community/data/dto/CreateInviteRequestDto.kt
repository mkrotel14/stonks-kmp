package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CreateInviteRequestDto(
    @SerialName("max_uses") val maximumUses: Long? = null,
    val expires: String? = null,
)
