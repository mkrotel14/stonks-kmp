package com.rdxlabs.stonks.feature.settings.account.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class ConfirmAccountDeletionRequestDto(
    val token: String,
)
