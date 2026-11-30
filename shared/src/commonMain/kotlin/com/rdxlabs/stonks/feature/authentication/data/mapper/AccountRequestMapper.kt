package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.feature.authentication.data.dto.EmailActionRequestDto
import com.rdxlabs.stonks.feature.authentication.data.dto.PasswordResetRequestDto
import com.rdxlabs.stonks.feature.authentication.data.dto.SignupRequestDto
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation

internal object AccountRequestMapper {
    fun fromRegistration(registration: AccountRegistration): SignupRequestDto = SignupRequestDto(
        email = registration.email,
        password = registration.password,
        invite = registration.invite,
        captcha = registration.captcha,
    )

    fun fromEmailRequest(request: AccountEmailRequest): EmailActionRequestDto = EmailActionRequestDto(
        email = request.email,
        captcha = request.captcha,
    )

    fun fromPasswordReset(confirmation: PasswordResetConfirmation): PasswordResetRequestDto =
        PasswordResetRequestDto(
            token = confirmation.token,
            password = confirmation.password,
            removeSessions = confirmation.removeSessions,
        )
}
