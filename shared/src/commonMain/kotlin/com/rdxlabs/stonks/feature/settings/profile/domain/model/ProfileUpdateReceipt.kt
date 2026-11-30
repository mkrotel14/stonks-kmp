package com.rdxlabs.stonks.feature.settings.profile.domain.model

public data class ProfileUpdateReceipt(
    val snapshot: ProfileSnapshot,
    val uploadedImages: Set<ProfileImageKind>,
) {
    /** True when Autumn uploads committed before the profile PATCH; those operations cannot be rolled back atomically. */
    public val uploadsCommittedBeforePatch: Boolean
        get() = uploadedImages.isNotEmpty()
}
