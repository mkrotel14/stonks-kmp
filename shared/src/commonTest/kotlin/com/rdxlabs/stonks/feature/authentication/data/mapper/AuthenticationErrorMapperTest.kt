package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.authentication.data.dto.AuthenticationErrorDto
import com.rdxlabs.stonks.feature.authentication.data.source.AuthenticationRemoteOperation
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthenticationErrorMapperTest {
    @Test
    fun mapsEveryKnownBackendTypeToASafeTypedError() {
        val cases = listOf(
            Case(AuthenticationRemoteOperation.CREATE_ACCOUNT, "CaptchaFailed", AppErrorCode.CAPTCHA_FAILED),
            Case(AuthenticationRemoteOperation.CREATE_ACCOUNT, "IncorrectData", AppErrorCode.INVALID_INPUT),
            Case(AuthenticationRemoteOperation.CREATE_ACCOUNT, "MissingInvite", AppErrorCode.INVITE_REQUIRED),
            Case(AuthenticationRemoteOperation.CREATE_ACCOUNT, "InvalidInvite", AppErrorCode.INVALID_INVITE),
            Case(
                AuthenticationRemoteOperation.CREATE_ACCOUNT,
                "CompromisedPassword",
                AppErrorCode.COMPROMISED_PASSWORD
            ),
            Case(AuthenticationRemoteOperation.CREATE_ACCOUNT, "ShortPassword", AppErrorCode.PASSWORD_TOO_SHORT),
            Case(AuthenticationRemoteOperation.VERIFY_EMAIL, "InvalidToken", AppErrorCode.INVALID_VERIFICATION_CODE),
            Case(
                AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET,
                "InvalidToken",
                AppErrorCode.INVALID_PASSWORD_RESET_TOKEN,
            ),
            Case(
                AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET,
                "CompromisedPassword",
                AppErrorCode.COMPROMISED_PASSWORD,
            ),
            Case(
                AuthenticationRemoteOperation.CONFIRM_PASSWORD_RESET,
                "ShortPassword",
                AppErrorCode.PASSWORD_TOO_SHORT,
            ),
            Case(AuthenticationRemoteOperation.COMPLETE_ONBOARDING, "InvalidUsername", AppErrorCode.INVALID_USERNAME),
            Case(AuthenticationRemoteOperation.COMPLETE_ONBOARDING, "FailedValidation", AppErrorCode.INVALID_USERNAME),
            Case(AuthenticationRemoteOperation.COMPLETE_ONBOARDING, "UsernameTaken", AppErrorCode.USERNAME_TAKEN),
            Case(AuthenticationRemoteOperation.COMPLETE_ONBOARDING, "AlreadyOnboarded", AppErrorCode.ALREADY_ONBOARDED),
            Case(AuthenticationRemoteOperation.COMPLETE_ONBOARDING, "InvalidSession", AppErrorCode.UNAUTHORIZED),
            Case(AuthenticationRemoteOperation.COMPLETE_ONBOARDING, "NotAuthenticated", AppErrorCode.UNAUTHORIZED),
        )

        cases.forEach { case ->
            val error = AuthenticationErrorMapper.toError(
                case.operation,
                HttpStatusCode.BadRequest,
                AuthenticationErrorDto(type = case.backendType, message = "unsafe server detail"),
            )
            assertEquals(case.expectedCode, error.code, case.backendType)
        }
    }

    private data class Case(
        val operation: AuthenticationRemoteOperation,
        val backendType: String,
        val expectedCode: AppErrorCode,
    )
}
