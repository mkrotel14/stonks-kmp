package com.rdxlabs.stonks.feature.settings.profile.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal enum class ProfileRemoveFieldDto {
    @SerialName("Avatar")
    AVATAR,
    @SerialName("StatusText")
    STATUS_TEXT,
    @SerialName("StatusPresence")
    STATUS_PRESENCE,
    @SerialName("ProfileContent")
    PROFILE_CONTENT,
    @SerialName("ProfileBackground")
    PROFILE_BACKGROUND,
    @SerialName("DisplayName")
    DISPLAY_NAME,
    @SerialName("Pronouns")
    PRONOUNS,
}
