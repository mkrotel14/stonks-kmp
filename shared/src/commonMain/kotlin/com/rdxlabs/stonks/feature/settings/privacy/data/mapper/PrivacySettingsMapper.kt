package com.rdxlabs.stonks.feature.settings.privacy.data.mapper

import com.rdxlabs.stonks.feature.settings.privacy.data.dto.PrivacyUserDto
import com.rdxlabs.stonks.feature.settings.privacy.domain.model.BlockedUser

internal object PrivacySettingsMapper {
    fun blockedUser(dto: PrivacyUserDto): BlockedUser = BlockedUser(
        id = dto.id.requireValue("user id"),
        username = dto.username.requireValue("username"),
        displayName = dto.displayName,
    )

    private fun String.requireValue(label: String): String = requireNotNull(takeIf(String::isNotBlank)) {
        "Missing $label."
    }
}
