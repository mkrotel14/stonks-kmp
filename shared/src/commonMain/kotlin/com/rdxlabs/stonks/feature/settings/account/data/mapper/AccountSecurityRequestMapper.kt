package com.rdxlabs.stonks.feature.settings.account.data.mapper

import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeEmailRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangePasswordRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeUsernameRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ConfirmAccountDeletionRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaVerificationDto
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification

internal object AccountSecurityRequestMapper {
    fun mfa(verification: MfaVerification): MfaVerificationDto = when (verification) {
        is MfaVerification.Password -> MfaVerificationDto(password = verification.value)
        is MfaVerification.Recovery -> MfaVerificationDto(recoveryCode = verification.code)
        is MfaVerification.Totp -> MfaVerificationDto(totpCode = verification.code)
    }

    fun totp(code: String): MfaVerificationDto = MfaVerificationDto(totpCode = code)

    fun username(request: ChangeUsernameRequest): ChangeUsernameRequestDto =
        ChangeUsernameRequestDto(request.username, request.currentPassword)

    fun email(request: ChangeEmailRequest): ChangeEmailRequestDto =
        ChangeEmailRequestDto(request.email, request.currentPassword)

    fun password(request: ChangePasswordRequest): ChangePasswordRequestDto =
        ChangePasswordRequestDto(request.newPassword, request.currentPassword)

    fun deletionConfirmation(request: ConfirmAccountDeletionRequest): ConfirmAccountDeletionRequestDto =
        ConfirmAccountDeletionRequestDto(request.token)
}
