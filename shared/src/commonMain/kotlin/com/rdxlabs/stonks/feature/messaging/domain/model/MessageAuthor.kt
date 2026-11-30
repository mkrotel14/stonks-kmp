package com.rdxlabs.stonks.feature.messaging.domain.model

public data class MessageAuthor(
    val id: String,
    val kind: Kind,
    val username: String,
    val displayName: String? = null,
    val discriminator: String? = null,
    val avatarFileId: String? = null,
    val pronouns: String? = null,
    val memberNickname: String? = null,
    val memberAvatarFileId: String? = null,
    val memberRoleIds: List<String> = emptyList(),
    val bot: Boolean = false,
) {
    public enum class Kind {
        USER,
        WEBHOOK,
        SYSTEM,
    }
}
