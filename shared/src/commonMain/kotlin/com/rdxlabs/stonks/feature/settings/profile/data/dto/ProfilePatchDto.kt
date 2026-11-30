package com.rdxlabs.stonks.feature.settings.profile.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ProfilePatchDto(
    @SerialName("display_name") val displayName: String? = null,
    val pronouns: String? = null,
    val avatar: String? = null,
    val status: ProfileStatusPatchDto? = null,
    val profile: ProfileDataPatchDto? = null,
    val remove: List<ProfileRemoveFieldDto> = emptyList(),
)
