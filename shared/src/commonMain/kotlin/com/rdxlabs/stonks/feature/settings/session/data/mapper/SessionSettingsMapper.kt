package com.rdxlabs.stonks.feature.settings.session.data.mapper

import com.rdxlabs.stonks.feature.settings.session.data.dto.EditSessionRequestDto
import com.rdxlabs.stonks.feature.settings.session.data.dto.SessionInfoDto
import com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession

internal object SessionSettingsMapper {
    fun session(dto: SessionInfoDto, currentSessionId: String): AccountSession = AccountSession(
        id = dto.id.requireValue("session id"),
        name = dto.name,
        isCurrent = dto.id == currentSessionId,
    )

    fun editRequest(name: String): EditSessionRequestDto = EditSessionRequestDto(name)

    private fun String.requireValue(label: String): String = requireNotNull(takeIf(String::isNotBlank)) {
        "Missing $label."
    }
}
