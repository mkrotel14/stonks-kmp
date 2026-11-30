package com.rdxlabs.stonks.feature.settings.profile.domain.validation

import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageKind

public object ProfileLimits {
    public const val TARGET_MAX_LENGTH: Int = 128
    public const val DISPLAY_NAME_MIN_LENGTH: Int = 2
    public const val DISPLAY_NAME_MAX_LENGTH: Int = 32
    public const val PRONOUNS_MIN_LENGTH: Int = 1
    public const val PRONOUNS_MAX_LENGTH: Int = 24
    public const val STATUS_TEXT_MAX_LENGTH: Int = 128
    public const val PROFILE_CONTENT_MAX_LENGTH: Int = 2_000
    public const val AVATAR_IMAGE_MAX_BYTES: Long = 4_000_000L
    public const val BACKGROUND_IMAGE_MAX_BYTES: Long = 6_000_000L

    public fun imageMaxBytes(kind: ProfileImageKind): Long = when (kind) {
        ProfileImageKind.AVATAR -> AVATAR_IMAGE_MAX_BYTES
        ProfileImageKind.BACKGROUND -> BACKGROUND_IMAGE_MAX_BYTES
    }
}
