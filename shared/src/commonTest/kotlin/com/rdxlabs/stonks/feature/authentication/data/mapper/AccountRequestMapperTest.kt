package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.feature.authentication.data.dto.EmailActionRequestDto
import com.rdxlabs.stonks.feature.authentication.data.dto.PasswordResetRequestDto
import com.rdxlabs.stonks.feature.authentication.data.dto.SignupRequestDto
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountRequestMapperTest {
    private val json = Json { explicitNulls = false }

    @Test
    fun serializesSignupWithOptionalInviteAndCaptchaUsingProtocolNames() {
        val dto = AccountRequestMapper.fromRegistration(
            AccountRegistration("user@example.com", " secret ", "invite-code", "captcha-token"),
        )

        assertEquals(
            """{"email":"user@example.com","password":" secret ","invite":"invite-code","captcha":"captcha-token"}""",
            json.encodeToString(SignupRequestDto.serializer(), dto),
        )
    }

    @Test
    fun omitsAbsentOptionalAccountFields() {
        val signup = AccountRequestMapper.fromRegistration(AccountRegistration("user@example.com", "password"))
        val email = AccountRequestMapper.fromEmailRequest(AccountEmailRequest("user@example.com"))

        assertEquals(
            """{"email":"user@example.com","password":"password"}""",
            json.encodeToString(SignupRequestDto.serializer(), signup),
        )
        assertEquals(
            """{"email":"user@example.com"}""",
            json.encodeToString(EmailActionRequestDto.serializer(), email),
        )
    }

    @Test
    fun serializesPasswordResetWithSnakeCaseRemoveSessions() {
        val dto = AccountRequestMapper.fromPasswordReset(
            PasswordResetConfirmation("reset-token", "new password", removeSessions = true),
        )

        assertEquals(
            """{"token":"reset-token","password":"new password","remove_sessions":true}""",
            json.encodeToString(PasswordResetRequestDto.serializer(), dto),
        )
    }
}
