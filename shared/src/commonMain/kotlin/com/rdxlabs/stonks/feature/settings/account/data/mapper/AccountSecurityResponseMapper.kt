package com.rdxlabs.stonks.feature.settings.account.data.mapper

import com.rdxlabs.stonks.feature.settings.account.data.dto.AccountInfoDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaStatusDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaTicketDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.TotpSecretDto
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountInfo
import com.rdxlabs.stonks.feature.settings.account.domain.model.AccountMfaMethod
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaStatus
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.RecoveryCodes
import com.rdxlabs.stonks.feature.settings.account.domain.model.TotpSecret
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidator

internal object AccountSecurityResponseMapper {
    fun account(dto: AccountInfoDto): AccountInfo {
        require(AccountSecurityValidator.validateId(dto.id, "account.id").isEmpty())
        require(AccountSecurityValidator.validateEmail(dto.email).isEmpty())
        return AccountInfo(dto.id, dto.email)
    }

    fun status(dto: MfaStatusDto): MfaStatus = MfaStatus(
        emailOtp = dto.emailOtp,
        trustedHandover = dto.trustedHandover,
        emailMfa = dto.emailMfa,
        totpMfa = dto.totpMfa,
        securityKeyMfa = dto.securityKeyMfa,
        recoveryActive = dto.recoveryActive,
    )

    fun methods(values: List<String>): List<AccountMfaMethod> = values.map { value ->
        when (value) {
            "Password" -> AccountMfaMethod.PASSWORD
            "Recovery" -> AccountMfaMethod.RECOVERY_CODE
            "Totp" -> AccountMfaMethod.TOTP
            else -> error("Unknown MFA method")
        }
    }

    fun ticket(dto: MfaTicketDto): MfaTicket {
        require(AccountSecurityValidator.validateId(dto.id, "ticket.id").isEmpty())
        require(AccountSecurityValidator.validateId(dto.accountId, "ticket.accountId").isEmpty())
        require(dto.validated)
        val ticket = MfaTicket(dto.token)
        require(AccountSecurityValidator.validate(ticket).isEmpty())
        return ticket
    }

    fun recoveryCodes(values: List<String>): RecoveryCodes {
        require(values.distinct().size == values.size)
        require(values.all { AccountSecurityValidator.validateRecoveryCode(it).isEmpty() })
        return RecoveryCodes(values.toList())
    }

    fun totpSecret(dto: TotpSecretDto): TotpSecret {
        require(dto.secret.length in 16..128)
        require(dto.secret.all { it in 'A'..'Z' || it in '2'..'7' })
        return TotpSecret(dto.secret)
    }
}
