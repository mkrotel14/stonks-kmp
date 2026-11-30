package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.data.dto.LoginResponseDto
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaChallenge
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential

internal object LoginResponseMapper {
    fun toModel(dto: LoginResponseDto): RemoteLoginResult = when (dto.result) {
        "Success" -> RemoteLoginResult.Success(
            SessionCredential(
                token = dto.token?.takeIf(String::isNotEmpty) ?: invalidResponse(),
                sessionId = dto.sessionId?.takeIf(String::isNotBlank) ?: invalidResponse(),
            ),
        )

        "MFA" -> RemoteLoginResult.MfaRequired(
            MfaChallenge(
                ticket = dto.ticket?.takeIf(String::isNotBlank) ?: invalidResponse(),
                allowedMethods = dto.allowedMethods.mapNotNull(::method),
            ),
        )

        "Disabled" -> RemoteLoginResult.Disabled
        else -> invalidResponse()
    }

    private fun method(value: String): MfaMethod? = when (value.lowercase()) {
        "password" -> MfaMethod.PASSWORD
        "recovery", "recovery_code" -> MfaMethod.RECOVERY_CODE
        "totp" -> MfaMethod.TOTP
        else -> null
    }

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(
            AppErrorCode.SERVER_FAILURE,
            "The server returned an invalid authentication response.",
            retryable = false,
        ),
    )
}
