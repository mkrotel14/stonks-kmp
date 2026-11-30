package com.rdxlabs.stonks.feature.settings.profile.data.model

import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileDetailsDto
import com.rdxlabs.stonks.feature.settings.profile.data.dto.ProfileUserDto

internal data class RemoteProfileSnapshot(
    val user: ProfileUserDto,
    val profile: ProfileDetailsDto,
)
