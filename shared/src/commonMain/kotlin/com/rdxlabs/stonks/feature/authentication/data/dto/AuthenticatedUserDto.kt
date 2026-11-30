package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AuthenticatedUserDto(
    @SerialName("_id") val id: String? = null,
    val username: String? = null,
)
