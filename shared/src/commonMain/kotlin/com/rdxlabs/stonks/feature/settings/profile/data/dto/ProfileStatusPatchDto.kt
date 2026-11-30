package com.rdxlabs.stonks.feature.settings.profile.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class ProfileStatusPatchDto(
    val text: String? = null,
    val presence: String? = null,
)
