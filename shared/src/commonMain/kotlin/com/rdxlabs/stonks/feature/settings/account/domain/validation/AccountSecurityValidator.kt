package com.rdxlabs.stonks.feature.settings.account.domain.validation

import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ConfirmAccountDeletionRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification

public object AccountSecurityValidator {
    public fun validate(request: ChangeUsernameRequest): List<AccountSecurityValidationIssue> = buildList {
        addAll(validateUsername(request.username))
        addAll(validatePassword(request.currentPassword, "currentPassword"))
    }

    public fun validate(request: ChangeEmailRequest): List<AccountSecurityValidationIssue> = buildList {
        addAll(validateEmail(request.email))
        addAll(validatePassword(request.currentPassword, "currentPassword"))
    }

    public fun validate(request: ChangePasswordRequest): List<AccountSecurityValidationIssue> = buildList {
        addAll(validatePassword(request.newPassword, "newPassword"))
        addAll(validatePassword(request.currentPassword, "currentPassword"))
        if (request.newPassword == request.currentPassword) add(
            issue(
                "newPassword",
                "must differ from the current password"
            )
        )
    }

    public fun validate(verification: MfaVerification): List<AccountSecurityValidationIssue> = when (verification) {
        is MfaVerification.Password -> validatePassword(verification.value, "password")
        is MfaVerification.Recovery -> validateRecoveryCode(verification.code)
        is MfaVerification.Totp -> validateTotpCode(verification.code)
    }

    public fun validate(request: ConfirmAccountDeletionRequest): List<AccountSecurityValidationIssue> =
        if (request.token.length == 32 && request.token.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
            emptyList()
        } else {
            listOf(issue("token", "must be a valid 32-character account deletion token"))
        }

    public fun validate(ticket: MfaTicket): List<AccountSecurityValidationIssue> =
        if (ticket.token.length in 1..2048 && ticket.token.none(Char::isWhitespace)) emptyList()
        else listOf(issue("ticket", "must be a non-blank token without whitespace"))

    public fun validateTotpCode(code: String): List<AccountSecurityValidationIssue> =
        if (code.length == 6 && code.all { it in '0'..'9' }) emptyList()
        else listOf(issue("totpCode", "must contain exactly 6 ASCII digits"))

    public fun validateRecoveryCode(code: String): List<AccountSecurityValidationIssue> =
        if (RECOVERY_CODE.matches(code)) emptyList()
        else listOf(issue("recoveryCode", "must use the generated xxxxx-xxxxx format"))

    public fun validateUsername(username: String): List<AccountSecurityValidationIssue> =
        if (username.length in 2..32 && username.all { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' }) {
            emptyList()
        } else {
            listOf(issue("username", "must contain 2 to 32 letters, digits, underscores, periods, or hyphens"))
        }

    public fun validateEmail(email: String): List<AccountSecurityValidationIssue> {
        val at = email.indexOf('@')
        val valid = email.length in 3..254 &&
                at in 1 until email.lastIndex &&
                at == email.lastIndexOf('@') &&
                email.none(Char::isWhitespace) &&
                email.substring(at + 1).contains('.') &&
                !email.startsWith('.') &&
                !email.substring(at + 1).startsWith('.') &&
                !email.endsWith('.')
        return if (valid) emptyList() else listOf(issue("email", "must be a valid email address"))
    }

    public fun validatePassword(password: String, field: String = "password"): List<AccountSecurityValidationIssue> =
        if (password.length in 8..1024) emptyList()
        else listOf(issue(field, "must contain 8 to 1024 characters"))

    public fun validateId(id: String, field: String = "id"): List<AccountSecurityValidationIssue> =
        if (id.length in 1..64 && id.all { it.isLetterOrDigit() }) emptyList()
        else listOf(issue(field, "must contain 1 to 64 alphanumeric characters"))

    private fun issue(field: String, message: String): AccountSecurityValidationIssue =
        AccountSecurityValidationIssue(field, message)

    private val RECOVERY_CODE: Regex = Regex("^[0-9a-hj-km-np-tv-z]{5}-[0-9a-hj-km-np-tv-z]{5}$")
}
