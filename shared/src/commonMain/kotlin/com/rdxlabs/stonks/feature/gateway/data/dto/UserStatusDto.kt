package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UserStatusDto(val text: String? = null, val presence: String? = null)
