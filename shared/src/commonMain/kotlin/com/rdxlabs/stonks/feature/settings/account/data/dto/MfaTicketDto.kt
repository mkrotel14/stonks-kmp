package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class MfaTicketDto(
    @SerialName("_id") val id: String,
    @SerialName("account_id") val accountId: String,
    val token: String,
    val validated: Boolean,
    val authorised: Boolean,
    @SerialName("last_totp_code") val lastTotpCode: String? = null,
)
