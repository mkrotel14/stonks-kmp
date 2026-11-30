package com.rdxlabs.stonks.feature.settings.profile.data.model

import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfilePresence

internal data class ResolvedProfileUpdate(
    val displayName: ProfileFieldEdit<String>,
    val pronouns: ProfileFieldEdit<String>,
    val statusText: ProfileFieldEdit<String>,
    val presence: ProfileFieldEdit<ProfilePresence>,
    val profileContent: ProfileFieldEdit<String>,
    val avatar: ProfileFieldEdit<String>,
    val background: ProfileFieldEdit<String>,
)
