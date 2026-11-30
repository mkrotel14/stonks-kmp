package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UnreadIdDto(val channel: String, val user: String)
