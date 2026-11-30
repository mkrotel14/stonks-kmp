package com.rdxlabs.stonks.feature.settings.profile.domain.model

public data class ProfileUpdate(
    val displayName: ProfileFieldEdit<String> = ProfileFieldEdit.Unchanged,
    val pronouns: ProfileFieldEdit<String> = ProfileFieldEdit.Unchanged,
    val statusText: ProfileFieldEdit<String> = ProfileFieldEdit.Unchanged,
    val presence: ProfileFieldEdit<ProfilePresence> = ProfileFieldEdit.Unchanged,
    val profileContent: ProfileFieldEdit<String> = ProfileFieldEdit.Unchanged,
    val avatar: ProfileImageEdit = ProfileImageEdit.Unchanged,
    val background: ProfileImageEdit = ProfileImageEdit.Unchanged,
)
