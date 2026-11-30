package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AccountInfoDto(
    @SerialName("_id") val id: String,
    val email: String,
)
