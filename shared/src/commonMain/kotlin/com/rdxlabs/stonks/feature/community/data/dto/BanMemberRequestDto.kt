package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class BanMemberRequestDto(
    val reason: String? = null,
    @SerialName("delete_message_seconds") val deleteMessageSeconds: Long? = null,
)
