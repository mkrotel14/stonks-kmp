package com.rdxlabs.stonks.feature.settings.account.data.source

import com.rdxlabs.stonks.feature.settings.account.data.dto.AccountInfoDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeEmailRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangePasswordRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeUsernameRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ConfirmAccountDeletionRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaStatusDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaTicketDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaVerificationDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.TotpSecretDto

internal interface AccountSecurityRemoteDataSource {
    suspend fun getAccountInfo(apiUrl: String, sessionToken: String): AccountInfoDto
    suspend fun getMfaStatus(apiUrl: String, sessionToken: String): MfaStatusDto
    suspend fun getMfaMethods(apiUrl: String, sessionToken: String): List<String>
    suspend fun acquireMfaTicket(apiUrl: String, sessionToken: String, verification: MfaVerificationDto): MfaTicketDto
    suspend fun viewRecoveryCodes(apiUrl: String, sessionToken: String, mfaTicket: String): List<String>
    suspend fun regenerateRecoveryCodes(apiUrl: String, sessionToken: String, mfaTicket: String): List<String>
    suspend fun generateTotpSecret(apiUrl: String, sessionToken: String, mfaTicket: String): TotpSecretDto
    suspend fun enableTotp(apiUrl: String, sessionToken: String, verification: MfaVerificationDto)
    suspend fun disableTotp(apiUrl: String, sessionToken: String, mfaTicket: String)
    suspend fun changeUsername(apiUrl: String, sessionToken: String, request: ChangeUsernameRequestDto)
    suspend fun changeEmail(
        apiUrl: String,
        sessionToken: String,
        request: ChangeEmailRequestDto,
        mfaTicket: String?,
    )

    suspend fun changePassword(
        apiUrl: String,
        sessionToken: String,
        request: ChangePasswordRequestDto,
        mfaTicket: String?,
    )

    suspend fun disableAccount(apiUrl: String, sessionToken: String, mfaTicket: String)
    suspend fun requestAccountDeletion(apiUrl: String, sessionToken: String, mfaTicket: String)
    suspend fun confirmAccountDeletion(apiUrl: String, request: ConfirmAccountDeletionRequestDto)
}
