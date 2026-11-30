package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.authentication.data.dto.AuthenticationErrorDto
import com.rdxlabs.stonks.feature.authentication.data.source.AuthenticationRemoteOperation
import io.ktor.http.HttpStatusCode

internal object AuthenticationErrorMapper {
    fun toError(
        operation: AuthenticationRemoteOperation,
        status: HttpStatusCode,
        error: AuthenticationErrorDto?,
    ): AppError {
        if (status == HttpStatusCode.TooManyRequests) {
            return AppError(
                AppErrorCode.RATE_LIMITED,
                "Authentication is temporarily rate limited.",
                retryable = true,
            )
        }
        if (status.value >= 500) return serverFailure()

        val known = knownError(operation, error?.type)
        if (known != null) return known

        if (status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden) {
            return unauthorized(operation)
        }
        if (status.value in 400..499) return invalidInput(operation)
        return serverFailure()
    }

    private fun knownError(operation: AuthenticationRemoteOperation, type: String?): AppError? = when {
        type == "CaptchaFailed" -> error(
            AppErrorCode.CAPTCHA_FAILED,
            "Captcha verification failed. Please try again.",
        )

        operation == AuthenticationRemoteOperation.CREATE_ACCOUNT && type == "MissingInvite" -> error(
            AppErrorCode.INVITE_REQUIRED,
            "An invite is required to create an account.",
        )

        operation == AuthenticationRemoteOperation.CREATE_ACCOUNT && type == "InvalidInvite" -> error(
            AppErrorCode.INVALID_INVITE,
            "The invite is invalid or expired.",
        )

        operation in passwordOperations && type == "CompromisedPassword" -> error(
            AppErrorCode.COMPROMISED_PASSWORD,
            "Choose a password that has not been compromised.",
        )

        operation in passwordOperations && type == "ShortPassword" -> error(
            AppErrorCode.PASSWORD_TOO_SHORT,
            "Choose a longer password.",
        )

        operation == AuthenticationRemoteOperation.VERIFY_EMAIL && type == "InvalidToken" -> error(
            AppErrorCode.INVALID_VERIFICATION_CODE,
            "The verification code is invalid or expired.",
        )

        operation == AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET && type == "InvalidToken" -> error(
            AppErrorCode.INVALID_PASSWORD_RESET_TOKEN,
            "The password reset token is invalid or expired.",
        )

        operation == AuthenticationRemoteOperation.COMPLETE_ONBOARDING &&
                type in setOf("InvalidUsername", "FailedValidation") -> error(
            AppErrorCode.INVALID_USERNAME,
            "The username is invalid.",
        )

        operation == AuthenticationRemoteOperation.COMPLETE_ONBOARDING && type == "UsernameTaken" -> error(
            AppErrorCode.USERNAME_TAKEN,
            "That username is already taken.",
        )

        operation == AuthenticationRemoteOperation.COMPLETE_ONBOARDING && type == "AlreadyOnboarded" -> error(
            AppErrorCode.ALREADY_ONBOARDED,
            "Account setup has already been completed.",
        )

        operation == AuthenticationRemoteOperation.COMPLETE_ONBOARDING &&
                type in setOf("InvalidSession", "NotAuthenticated") -> error(
            AppErrorCode.UNAUTHORIZED,
            "Your session expired. Log in again.",
        )

        else -> null
    }

    private fun unauthorized(operation: AuthenticationRemoteOperation): AppError = error(
        AppErrorCode.UNAUTHORIZED,
        when (operation) {
            AuthenticationRemoteOperation.VERIFY_EMAIL -> "The verification code could not be accepted."
            AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET -> "The password reset could not be authenticated."
            AuthenticationRemoteOperation.COMPLETE_ONBOARDING,
            AuthenticationRemoteOperation.RESTORE_SESSION,
                -> "Your session expired. Log in again."

            AuthenticationRemoteOperation.CREATE_ACCOUNT -> "The account request could not be verified."
            AuthenticationRemoteOperation.RESEND_VERIFICATION -> "The verification request could not be authenticated."
            AuthenticationRemoteOperation.REQUEST_PASSWORD_RESET -> "The password reset request could not be authenticated."
            AuthenticationRemoteOperation.LOGIN -> "The server could not verify those details."
            AuthenticationRemoteOperation.LOGOUT -> "The session could not be closed remotely."
        },
    )

    private fun invalidInput(operation: AuthenticationRemoteOperation): AppError = error(
        AppErrorCode.INVALID_INPUT,
        when (operation) {
            AuthenticationRemoteOperation.CREATE_ACCOUNT -> "The account details were not accepted."
            AuthenticationRemoteOperation.RESEND_VERIFICATION -> "The verification request was not accepted."
            AuthenticationRemoteOperation.REQUEST_PASSWORD_RESET -> "The password reset request was not accepted."
            AuthenticationRemoteOperation.VERIFY_EMAIL -> "The verification code could not be accepted."
            AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET -> "The new password was not accepted."
            AuthenticationRemoteOperation.COMPLETE_ONBOARDING -> "The username could not be accepted."
            AuthenticationRemoteOperation.LOGIN -> "The login details were not accepted."
            AuthenticationRemoteOperation.RESTORE_SESSION -> "The session could not be restored."
            AuthenticationRemoteOperation.LOGOUT -> "The session could not be closed remotely."
        },
    )

    private fun serverFailure(): AppError = AppError(
        AppErrorCode.SERVER_FAILURE,
        "The server could not complete the authentication request.",
        retryable = true,
    )

    private fun error(code: AppErrorCode, message: String): AppError = AppError(code, message, retryable = false)

    private val passwordOperations: Set<AuthenticationRemoteOperation> = setOf(
        AuthenticationRemoteOperation.CREATE_ACCOUNT,
        AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET,
    )
}
