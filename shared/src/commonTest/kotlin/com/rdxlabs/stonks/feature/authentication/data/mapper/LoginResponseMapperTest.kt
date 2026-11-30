package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.data.dto.LoginResponseDto
import com.rdxlabs.stonks.feature.authentication.data.model.RemoteLoginResult
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class LoginResponseMapperTest {
    @Test
    fun mapsSuccessfulCredentialsForSecureStorage() {
        val result = LoginResponseMapper.toModel(
            LoginResponseDto(result = "Success", sessionId = "session-id", token = "secret-token"),
        )

        val success = assertIs<RemoteLoginResult.Success>(result)
        assertEquals("session-id", success.credential.sessionId)
        assertEquals("secret-token", success.credential.token)
    }

    @Test
    fun mapsKnownMfaMethodsAndIgnoresUnknownMethods() {
        val result = LoginResponseMapper.toModel(
            LoginResponseDto(
                result = "MFA",
                ticket = "ticket",
                allowedMethods = listOf("Password", "Recovery", "Totp", "FutureMethod"),
            ),
        )

        assertEquals(
            listOf(MfaMethod.PASSWORD, MfaMethod.RECOVERY_CODE, MfaMethod.TOTP),
            assertIs<RemoteLoginResult.MfaRequired>(result).challenge.allowedMethods,
        )
    }

    @Test
    fun rejectsIncompleteSuccessResponses() {
        assertFailsWith<DataException> {
            LoginResponseMapper.toModel(LoginResponseDto(result = "Success", token = "secret-token"))
        }
    }
}
