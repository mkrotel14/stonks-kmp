package com.rdxlabs.stonks.feature.settings.profile.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class ProfileDataPatchDto(
    val content: String? = null,
    val background: String? = null,
)
