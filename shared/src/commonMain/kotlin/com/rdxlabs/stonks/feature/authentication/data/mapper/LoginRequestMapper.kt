package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.feature.authentication.data.dto.MfaLoginRequestDto
import com.rdxlabs.stonks.feature.authentication.data.dto.MfaResponseDto
import com.rdxlabs.stonks.feature.authentication.data.dto.PasswordLoginRequestDto
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission

internal object LoginRequestMapper {
    fun fromCredentials(credentials: EmailPasswordLogin, clientName: String): PasswordLoginRequestDto =
        PasswordLoginRequestDto(credentials.email, credentials.password, clientName)

    fun fromMfa(submission: MfaSubmission, clientName: String): MfaLoginRequestDto = MfaLoginRequestDto(
        ticket = submission.ticket,
        response = when (submission.method) {
            MfaMethod.PASSWORD -> MfaResponseDto(password = submission.code)
            MfaMethod.RECOVERY_CODE -> MfaResponseDto(recoveryCode = submission.code)
            MfaMethod.TOTP -> MfaResponseDto(totpCode = submission.code)
        },
        friendlyName = clientName,
    )
}
