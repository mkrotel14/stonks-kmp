package com.rdxlabs.stonks.feature.settings.profile.domain.model

public data class ProfileSnapshot(
    val id: String,
    val username: String,
    val displayName: String?,
    val pronouns: String?,
    val avatar: ProfileAsset?,
    val statusText: String?,
    val presence: ProfilePresence?,
    val profileContent: String?,
    val background: ProfileAsset?,
)
