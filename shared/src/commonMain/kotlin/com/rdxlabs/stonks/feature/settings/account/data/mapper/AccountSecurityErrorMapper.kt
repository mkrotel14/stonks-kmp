package com.rdxlabs.stonks.feature.settings.account.data.mapper

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.settings.account.data.dto.AccountSecurityErrorDto
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRejection
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRemoteException
import com.rdxlabs.stonks.feature.settings.account.data.source.AccountSecurityRemoteOperation
import io.ktor.http.HttpStatusCode

internal object AccountSecurityErrorMapper {
    fun exception(
        operation: AccountSecurityRemoteOperation,
        status: HttpStatusCode,
        body: AccountSecurityErrorDto?,
        mfaTicketSent: Boolean,
    ): AccountSecurityRemoteException {
        val type = body?.type
        val rejection = when {
            type == "InvalidSession" || type == "NotAuthenticated" -> AccountSecurityRejection.SESSION
            type == "InvalidToken" && mfaTicketSent -> AccountSecurityRejection.MFA_TICKET
            type in setOf("InvalidToken", "InvalidCredentials", "DisallowedMFAMethod") ->
                AccountSecurityRejection.MFA_VERIFICATION

            else -> AccountSecurityRejection.OTHER
        }
        return AccountSecurityRemoteException(error(operation, status, type), rejection)
    }

    private fun error(
        operation: AccountSecurityRemoteOperation,
        status: HttpStatusCode,
        type: String?,
    ): AppError = when {
        status == HttpStatusCode.TooManyRequests -> appError(
            AppErrorCode.RATE_LIMITED,
            "Account security requests are temporarily rate limited.",
            retryable = true,
        )

        status.value >= 500 -> serverFailure()
        type == "UsernameTaken" -> appError(AppErrorCode.USERNAME_TAKEN, "That username is already taken.")
        type in setOf("InvalidUsername", "FailedValidation") &&
                operation == AccountSecurityRemoteOperation.CHANGE_USERNAME ->
            appError(AppErrorCode.INVALID_USERNAME, "The username is invalid.")

        type == "CompromisedPassword" ->
            appError(AppErrorCode.COMPROMISED_PASSWORD, "Choose a password that has not been compromised.")

        type == "ShortPassword" -> appError(AppErrorCode.PASSWORD_TOO_SHORT, "Choose a longer password.")
        type == "InvalidSession" || type == "NotAuthenticated" ->
            appError(AppErrorCode.UNAUTHORIZED, "Your session expired. Log in again.")

        type == "InvalidToken" && operation == AccountSecurityRemoteOperation.CONFIRM_ACCOUNT_DELETION ->
            appError(AppErrorCode.UNAUTHORIZED, "The account deletion token is invalid or expired.")

        type == "InvalidToken" && operation == AccountSecurityRemoteOperation.ACQUIRE_MFA_TICKET ->
            appError(AppErrorCode.UNAUTHORIZED, "The MFA response is invalid or expired.")

        type == "InvalidToken" && operation == AccountSecurityRemoteOperation.ENABLE_TOTP ->
            appError(AppErrorCode.UNAUTHORIZED, "The TOTP code is invalid or expired.")

        type == "InvalidToken" -> appError(AppErrorCode.UNAUTHORIZED, "The MFA ticket is invalid or expired.")
        type == "InvalidCredentials" -> appError(AppErrorCode.UNAUTHORIZED, "The supplied credentials are invalid.")
        type == "DisallowedMFAMethod" ->
            appError(AppErrorCode.INVALID_INPUT, "That MFA method is not available for this account.")

        status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden ->
            appError(AppErrorCode.UNAUTHORIZED, "The account security request was not authorized.")

        status == HttpStatusCode.NotFound -> appError(AppErrorCode.NOT_FOUND, "The account resource was not found.")
        status.value in 400..499 -> appError(
            AppErrorCode.INVALID_INPUT,
            "The account security request was not accepted."
        )

        else -> serverFailure()
    }

    private fun serverFailure(): AppError = appError(
        AppErrorCode.SERVER_FAILURE,
        "The server could not complete the account security request.",
        retryable = true,
    )

    private fun appError(code: AppErrorCode, message: String, retryable: Boolean = false): AppError =
        AppError(code, message, retryable)
}
