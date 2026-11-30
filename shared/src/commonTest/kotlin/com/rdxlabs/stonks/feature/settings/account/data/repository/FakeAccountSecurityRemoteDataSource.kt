package com.rdxlabs.stonks.feature.settings.account.data.repository

import com.rdxlabs.stonks.feature.settings.account.data.dto.AccountInfoDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeEmailRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangePasswordRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeUsernameRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ConfirmAccountDeletionRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaStatusDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaTicketDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaVerificationDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.TotpSecretDto
import com.rdxlabs.stonks.feature.settings.account.data.source.AccountSecurityRemoteDataSource

internal class FakeAccountSecurityRemoteDataSource : AccountSecurityRemoteDataSource {
    var failure: Throwable? = null
    val calls = mutableListOf<String>()
    var lastApi: String? = null
    var lastSessionToken: String? = null

    private fun call(name: String, api: String, token: String) {
        failure?.let { throw it }
        calls += name
        lastApi = api
        lastSessionToken = token
    }

    override suspend fun getAccountInfo(apiUrl: String, sessionToken: String): AccountInfoDto {
        call("account", apiUrl, sessionToken)
        return AccountInfoDto("account1", "user@example.com")
    }

    override suspend fun getMfaStatus(apiUrl: String, sessionToken: String): MfaStatusDto {
        call("status", apiUrl, sessionToken)
        return MfaStatusDto(totpMfa = true)
    }

    override suspend fun getMfaMethods(apiUrl: String, sessionToken: String): List<String> {
        call("methods", apiUrl, sessionToken)
        return listOf("Totp")
    }

    override suspend fun acquireMfaTicket(
        apiUrl: String,
        sessionToken: String,
        verification: MfaVerificationDto,
    ): MfaTicketDto {
        call("ticket", apiUrl, sessionToken)
        return MfaTicketDto("ticket1", "account1", "mfa-ticket", true, false)
    }

    override suspend fun viewRecoveryCodes(apiUrl: String, sessionToken: String, mfaTicket: String): List<String> {
        call("viewRecovery", apiUrl, sessionToken)
        return listOf("abcde-fghjk")
    }

    override suspend fun regenerateRecoveryCodes(
        apiUrl: String,
        sessionToken: String,
        mfaTicket: String
    ): List<String> {
        call("regenerateRecovery", apiUrl, sessionToken)
        return listOf("12345-67890")
    }

    override suspend fun generateTotpSecret(apiUrl: String, sessionToken: String, mfaTicket: String): TotpSecretDto {
        call("generateTotp", apiUrl, sessionToken)
        return TotpSecretDto("JBSWY3DPEHPK3PXP")
    }

    override suspend fun enableTotp(apiUrl: String, sessionToken: String, verification: MfaVerificationDto) {
        call("enableTotp", apiUrl, sessionToken)
    }

    override suspend fun disableTotp(apiUrl: String, sessionToken: String, mfaTicket: String) {
        call("disableTotp", apiUrl, sessionToken)
    }

    override suspend fun changeUsername(apiUrl: String, sessionToken: String, request: ChangeUsernameRequestDto) {
        call("username", apiUrl, sessionToken)
    }

    override suspend fun changeEmail(
        apiUrl: String,
        sessionToken: String,
        request: ChangeEmailRequestDto,
        mfaTicket: String?,
    ) {
        call("email", apiUrl, sessionToken)
    }

    override suspend fun changePassword(
        apiUrl: String,
        sessionToken: String,
        request: ChangePasswordRequestDto,
        mfaTicket: String?,
    ) {
        call("password", apiUrl, sessionToken)
    }

    override suspend fun disableAccount(apiUrl: String, sessionToken: String, mfaTicket: String) {
        call("disableAccount", apiUrl, sessionToken)
    }

    override suspend fun requestAccountDeletion(apiUrl: String, sessionToken: String, mfaTicket: String) {
        call("deleteAccount", apiUrl, sessionToken)
    }

    override suspend fun confirmAccountDeletion(apiUrl: String, request: ConfirmAccountDeletionRequestDto) {
        failure?.let { throw it }
        calls += "confirmDeletion"
        lastApi = apiUrl
        lastSessionToken = null
    }
}
