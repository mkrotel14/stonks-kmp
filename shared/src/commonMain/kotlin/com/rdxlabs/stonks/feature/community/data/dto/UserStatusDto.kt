package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UserStatusDto(
    val text: String? = null,
    val presence: String? = null,
)
