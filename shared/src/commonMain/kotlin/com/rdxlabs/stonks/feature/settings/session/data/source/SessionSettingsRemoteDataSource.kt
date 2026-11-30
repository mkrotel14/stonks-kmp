package com.rdxlabs.stonks.feature.settings.session.data.source

import com.rdxlabs.stonks.feature.settings.session.data.dto.EditSessionRequestDto
import com.rdxlabs.stonks.feature.settings.session.data.dto.SessionInfoDto

internal interface SessionSettingsRemoteDataSource {
    suspend fun list(apiUrl: String, token: String): List<SessionInfoDto>

    suspend fun rename(
        apiUrl: String,
        token: String,
        sessionId: String,
        request: EditSessionRequestDto,
    ): SessionInfoDto

    suspend fun revoke(apiUrl: String, token: String, sessionId: String, mfaTicket: String)

    suspend fun revokeAll(apiUrl: String, token: String, revokeSelf: Boolean, mfaTicket: String)
}
