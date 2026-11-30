package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.data.repository.AuthenticationFixtures
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountLifecycleUseCasesTest {
    private val deployment = AuthenticationFixtures.deployment()

    @Test
    fun signupNormalizesAddressAndInviteButPreservesSecrets() = runTest {
        val repository = FakeAuthenticationRepository()

        val result = SignUpUseCase(repository)(
            deployment,
            email = " user@example.com ",
            password = " secret phrase ",
            invite = " invite-code ",
            captcha = " captcha token ",
        )

        assertIs<OperationResult.Success<Unit>>(result)
        val request = requireNotNull(repository.receivedRegistration)
        assertEquals("user@example.com", request.email)
        assertEquals(" secret phrase ", request.password)
        assertEquals("invite-code", request.invite)
        assertEquals(" captcha token ", request.captcha)
    }

    @Test
    fun emailActionsNormalizeEmailAndOmitBlankCaptcha() = runTest {
        val repository = FakeAuthenticationRepository()

        ResendVerificationUseCase(repository)(deployment, " user@example.com ", "  ")
        assertEquals("user@example.com", repository.receivedEmailRequest?.email)
        assertNull(repository.receivedEmailRequest?.captcha)

        RequestPasswordResetUseCase(repository)(deployment, " reset@example.com ", "captcha")
        assertEquals("reset@example.com", repository.receivedEmailRequest?.email)
        assertEquals("captcha", repository.receivedEmailRequest?.captcha)
    }

    @Test
    fun verificationRejectsTraversalSegmentsAndTrimsValidCodes() = runTest {
        val repository = FakeAuthenticationRepository()

        val invalid = VerifyEmailUseCase(repository)(deployment, " .. ")
        assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(invalid).error.code)
        assertNull(repository.receivedVerificationCode)

        assertIs<OperationResult.Success<Unit>>(VerifyEmailUseCase(repository)(deployment, " code/with parts "))
        assertEquals("code/with parts", repository.receivedVerificationCode)
    }

    @Test
    fun resetConfirmationPreservesPasswordAndRemoveSessions() = runTest {
        val repository = FakeAuthenticationRepository()

        val result = ConfirmPasswordResetUseCase(repository)(
            deployment,
            token = " reset-token ",
            password = " new password ",
            removeSessions = true,
        )

        assertIs<OperationResult.Success<Unit>>(result)
        val confirmation = requireNotNull(repository.receivedResetConfirmation)
        assertEquals("reset-token", confirmation.token)
        assertEquals(" new password ", confirmation.password)
        assertTrue(confirmation.removeSessions)
    }
}
