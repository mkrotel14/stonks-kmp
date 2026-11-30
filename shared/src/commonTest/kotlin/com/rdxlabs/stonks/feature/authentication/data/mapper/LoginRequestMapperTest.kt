package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.feature.authentication.data.dto.MfaLoginRequestDto
import com.rdxlabs.stonks.feature.authentication.data.dto.PasswordLoginRequestDto
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class LoginRequestMapperTest {
    private val json = Json { explicitNulls = false }

    @Test
    fun mapsPasswordLoginWithoutNormalizingThePassword() {
        val dto = LoginRequestMapper.fromCredentials(
            EmailPasswordLogin("user@example.com", " secret phrase "),
            "Stonks Android",
        )

        assertEquals(
            """{"email":"user@example.com","password":" secret phrase ","friendly_name":"Stonks Android"}""",
            json.encodeToString(PasswordLoginRequestDto.serializer(), dto),
        )
    }

    @Test
    fun mapsEachMfaMethodToItsProtocolField() {
        val password = LoginRequestMapper.fromMfa(
            MfaSubmission("ticket", MfaMethod.PASSWORD, "secret"),
            "Stonks iOS",
        )
        val recovery = LoginRequestMapper.fromMfa(
            MfaSubmission("ticket", MfaMethod.RECOVERY_CODE, "recovery"),
            "Stonks iOS",
        )
        val totp = LoginRequestMapper.fromMfa(
            MfaSubmission("ticket", MfaMethod.TOTP, "123456"),
            "Stonks iOS",
        )

        assertEquals("secret", password.response.password)
        assertEquals("recovery", recovery.response.recoveryCode)
        assertEquals("123456", totp.response.totpCode)
        json.encodeToString(MfaLoginRequestDto.serializer(), totp)
    }
}
