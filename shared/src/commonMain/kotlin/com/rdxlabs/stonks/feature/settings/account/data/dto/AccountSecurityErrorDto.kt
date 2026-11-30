package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class AccountSecurityErrorDto(
    val type: String? = null,
    val error: String? = null,
    val message: String? = null,
)
