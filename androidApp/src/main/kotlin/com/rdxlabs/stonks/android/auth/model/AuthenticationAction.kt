package com.rdxlabs.stonks.android.auth.model

import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod

public sealed interface AuthenticationAction {
    public data class EmailChanged(val value: String) : AuthenticationAction
    public data class PasswordChanged(val value: String) : AuthenticationAction
    public data class InviteChanged(val value: String) : AuthenticationAction
    public data class CaptchaCompleted(val token: String) : AuthenticationAction
    public data class CaptchaFailed(val message: String) : AuthenticationAction
    public data class VerificationCodeChanged(val value: String) : AuthenticationAction
    public data class ResetTokenChanged(val value: String) : AuthenticationAction
    public data class NewPasswordChanged(val value: String) : AuthenticationAction
    public data class RemoveSessionsChanged(val value: Boolean) : AuthenticationAction
    public data class UsernameChanged(val value: String) : AuthenticationAction
    public data class MfaMethodChanged(val value: MfaMethod) : AuthenticationAction
    public data class MfaCodeChanged(val value: String) : AuthenticationAction
    public data class Navigate(val route: AuthenticationRoute) : AuthenticationAction
    public data object Login : AuthenticationAction
    public data object SignUp : AuthenticationAction
    public data object CompleteMfa : AuthenticationAction
    public data object CompleteOnboarding : AuthenticationAction
    public data object ResendVerification : AuthenticationAction
    public data object VerifyEmail : AuthenticationAction
    public data object RequestPasswordReset : AuthenticationAction
    public data object ConfirmPasswordReset : AuthenticationAction
    public data object Logout : AuthenticationAction
    public data object DismissMessage : AuthenticationAction
}
