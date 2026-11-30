package com.rdxlabs.stonks.android.auth.model

import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticatedUser
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaChallenge
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public data class AuthenticationUiState(
    val deployment: Deployment,
    val route: AuthenticationRoute = AuthenticationRoute.RESTORING,
    val isLoading: Boolean = true,
    val email: String = "",
    val password: String = "",
    val invite: String = "",
    val captchaToken: String? = null,
    val verificationCode: String = "",
    val resetToken: String = "",
    val newPassword: String = "",
    val removeSessions: Boolean = true,
    val username: String = "",
    val mfaChallenge: MfaChallenge? = null,
    val mfaMethod: MfaMethod? = null,
    val mfaCode: String = "",
    val authenticatedUser: AuthenticatedUser? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
) {
    val captchaRequired: Boolean
        get() = deployment.capabilities.captcha.enabled

    val captchaSiteKey: String?
        get() = deployment.capabilities.captcha.siteKey
}
