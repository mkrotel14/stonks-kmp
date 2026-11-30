package com.rdxlabs.stonks.feature.gateway.domain.model

public data class User(
    val id: String,
    val username: String,
    val discriminator: String?,
    val displayName: String?,
    val pronouns: String?,
    val avatar: FileReference?,
    val status: UserStatus?,
    val online: Boolean,
    val privileged: Boolean,
    val relationship: String?,
    val botOwnerId: String?,
)
