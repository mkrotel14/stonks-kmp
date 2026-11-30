package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.data.repository.AuthenticationFixtures
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LoginUseCaseTest {
    @Test
    fun trimsEmailButPreservesPasswordExactly() = runTest {
        val repository = FakeAuthenticationRepository()

        LoginUseCase(repository)(
            AuthenticationFixtures.deployment(),
            " user@example.com ",
            " secret phrase ",
        )

        assertEquals("user@example.com", repository.receivedCredentials?.email)
        assertEquals(" secret phrase ", repository.receivedCredentials?.password)
    }

    @Test
    fun rejectsMissingCredentialsBeforeCallingTheRepository() = runTest {
        val repository = FakeAuthenticationRepository()

        val result = LoginUseCase(repository)(AuthenticationFixtures.deployment(), " ", "password")

        assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(result).error.code)
        assertEquals(null, repository.receivedCredentials)
    }
}
