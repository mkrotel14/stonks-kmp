package com.rdxlabs.stonks.android.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.android.auth.model.AuthenticationAction
import com.rdxlabs.stonks.android.auth.model.AuthenticationRoute
import com.rdxlabs.stonks.android.auth.model.AuthenticationUiState
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationOperationController
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.model.LoginOutcome
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.authentication.domain.usecase.CompleteMfaUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.CompleteOnboardingUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.ConfirmPasswordResetUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.LoginUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.LogoutUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.RequestPasswordResetUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.ResendVerificationUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.RestoreSessionUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.SignUpUseCase
import com.rdxlabs.stonks.feature.authentication.domain.usecase.VerifyEmailUseCase
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

public class AuthenticationViewModel(
    private val deployment: Deployment,
    repository: AuthenticationRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {
    private val login = LoginUseCase(repository)
    private val signUp = SignUpUseCase(repository)
    private val completeMfa = CompleteMfaUseCase(repository)
    private val completeOnboarding = CompleteOnboardingUseCase(repository)
    private val resendVerification = ResendVerificationUseCase(repository)
    private val verifyEmail = VerifyEmailUseCase(repository)
    private val requestPasswordReset = RequestPasswordResetUseCase(repository)
    private val confirmPasswordReset = ConfirmPasswordResetUseCase(repository)
    private val restoreSession = RestoreSessionUseCase(repository)
    private val logout = LogoutUseCase(repository)
    private val operationController = AuthenticationOperationController()
    private var operationJob: Job? = null

    private val _uiState = MutableStateFlow(AuthenticationUiState(deployment = deployment))
    public val uiState: StateFlow<AuthenticationUiState> = _uiState.asStateFlow()

    init {
        restore()
    }

    public fun onAction(action: AuthenticationAction) {
        when (action) {
            is AuthenticationAction.EmailChanged -> update { copy(email = action.value) }
            is AuthenticationAction.PasswordChanged -> update { copy(password = action.value) }
            is AuthenticationAction.InviteChanged -> update { copy(invite = action.value) }
            is AuthenticationAction.CaptchaCompleted -> update {
                copy(captchaToken = action.token, errorMessage = null)
            }

            is AuthenticationAction.CaptchaFailed -> update {
                copy(captchaToken = null, errorMessage = action.message)
            }

            is AuthenticationAction.VerificationCodeChanged -> update { copy(verificationCode = action.value) }
            is AuthenticationAction.ResetTokenChanged -> update { copy(resetToken = action.value) }
            is AuthenticationAction.NewPasswordChanged -> update { copy(newPassword = action.value) }
            is AuthenticationAction.RemoveSessionsChanged -> update { copy(removeSessions = action.value) }
            is AuthenticationAction.UsernameChanged -> update { copy(username = action.value) }
            is AuthenticationAction.MfaMethodChanged -> update { copy(mfaMethod = action.value, mfaCode = "") }
            is AuthenticationAction.MfaCodeChanged -> update { copy(mfaCode = action.value) }
            is AuthenticationAction.Navigate -> navigate(action.route)
            AuthenticationAction.Login -> submitLogin()
            AuthenticationAction.SignUp -> submitSignUp()
            AuthenticationAction.CompleteMfa -> submitMfa()
            AuthenticationAction.CompleteOnboarding -> submitOnboarding()
            AuthenticationAction.ResendVerification -> submitResendVerification()
            AuthenticationAction.VerifyEmail -> submitVerifyEmail()
            AuthenticationAction.RequestPasswordReset -> submitRequestPasswordReset()
            AuthenticationAction.ConfirmPasswordReset -> submitConfirmPasswordReset()
            AuthenticationAction.Logout -> submitLogout()
            AuthenticationAction.DismissMessage -> update { copy(errorMessage = null, successMessage = null) }
        }
    }

    private fun restore() = launchOperation(
        block = { restoreSession(deployment) },
        onSuccess = { session ->
            when (session) {
                is AuthenticationSession.Authenticated -> authenticated(session.user)
                AuthenticationSession.Onboarding -> copy(route = AuthenticationRoute.ONBOARDING, isLoading = false)
                null -> copy(route = AuthenticationRoute.LOGIN, isLoading = false)
            }
        },
    )

    private fun submitLogin() {
        val state = _uiState.value
        launchOperation(
            block = { login(deployment, state.email, state.password) },
            onSuccess = { outcome -> applyLoginOutcome(outcome) },
        )
    }

    private fun submitSignUp() {
        val state = _uiState.value
        if (!captchaReady(state)) return
        launchOperation(
            block = { signUp(deployment, state.email, state.password, state.invite, state.captchaToken) },
            clearCaptcha = true,
            onSuccess = {
                if (deployment.capabilities.emailVerification) {
                    copy(
                        route = AuthenticationRoute.VERIFY_EMAIL,
                        password = "",
                        isLoading = false,
                        successMessage = "Account created. Check your email for a verification code.",
                    )
                } else {
                    copy(
                        route = AuthenticationRoute.LOGIN,
                        password = "",
                        isLoading = false,
                        successMessage = "Account created. You can now sign in.",
                    )
                }
            },
        )
    }

    private fun submitMfa() {
        val state = _uiState.value
        val challenge = state.mfaChallenge ?: return showError("The MFA challenge is no longer available.")
        val method = state.mfaMethod ?: return showError("Choose an authentication method.")
        launchOperation(
            block = { completeMfa(deployment, challenge.ticket, method, state.mfaCode) },
            onSuccess = { outcome -> applyLoginOutcome(outcome) },
        )
    }

    private fun submitOnboarding() {
        val username = _uiState.value.username
        launchOperation(
            block = { completeOnboarding(deployment, username) },
            onSuccess = { session -> authenticated(session.user) },
        )
    }

    private fun submitResendVerification() {
        val state = _uiState.value
        if (!captchaReady(state)) return
        launchOperation(
            block = { resendVerification(deployment, state.email, state.captchaToken) },
            clearCaptcha = true,
            onSuccess = { copy(isLoading = false, successMessage = "A new verification email was sent.") },
        )
    }

    private fun submitVerifyEmail() {
        val code = _uiState.value.verificationCode
        launchOperation(
            block = { verifyEmail(deployment, code) },
            onSuccess = {
                copy(
                    route = AuthenticationRoute.LOGIN,
                    verificationCode = "",
                    isLoading = false,
                    successMessage = "Email verified. You can now sign in.",
                )
            },
        )
    }

    private fun submitRequestPasswordReset() {
        val state = _uiState.value
        if (!captchaReady(state)) return
        launchOperation(
            block = { requestPasswordReset(deployment, state.email, state.captchaToken) },
            clearCaptcha = true,
            onSuccess = {
                copy(
                    route = AuthenticationRoute.CONFIRM_PASSWORD_RESET,
                    isLoading = false,
                    successMessage = "If that account exists, a reset token has been sent.",
                )
            },
        )
    }

    private fun submitConfirmPasswordReset() {
        val state = _uiState.value
        launchOperation(
            block = {
                confirmPasswordReset(
                    deployment,
                    state.resetToken,
                    state.newPassword,
                    state.removeSessions,
                )
            },
            onSuccess = {
                copy(
                    route = AuthenticationRoute.LOGIN,
                    resetToken = "",
                    newPassword = "",
                    isLoading = false,
                    successMessage = "Password changed. Sign in with your new password.",
                )
            },
        )
    }

    private fun submitLogout() = launchOperation(
        block = { logout(deployment) },
        onSuccess = {
            AuthenticationUiState(
                deployment = deployment,
                route = AuthenticationRoute.LOGIN,
                isLoading = false,
                successMessage = "Signed out.",
            )
        },
    )

    private fun navigate(route: AuthenticationRoute) {
        operationJob?.cancel()
        operationController.invalidate()
        update {
            copy(
                route = route,
                isLoading = false,
                password = if (route == AuthenticationRoute.LOGIN) password else "",
                captchaToken = null,
                errorMessage = null,
                successMessage = null,
            )
        }
    }

    private fun <T> launchOperation(
        clearCaptcha: Boolean = false,
        block: suspend () -> OperationResult<T>,
        onSuccess: AuthenticationUiState.(T) -> AuthenticationUiState,
    ) {
        operationJob?.cancel()
        val operation = operationController.begin()
        update { copy(isLoading = true, errorMessage = null, successMessage = null) }
        operationJob = viewModelScope.launch(dispatcher) {
            val result = block()
            operation.commit {
                _uiState.value = when (result) {
                    is OperationResult.Success -> _uiState.value.onSuccess(result.value)
                    is OperationResult.Failure -> _uiState.value.copy(
                        isLoading = false,
                        captchaToken = if (clearCaptcha) null else _uiState.value.captchaToken,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }

    private fun AuthenticationUiState.applyLoginOutcome(outcome: LoginOutcome): AuthenticationUiState =
        when (outcome) {
            is LoginOutcome.Authenticated -> authenticated(outcome.user)
            LoginOutcome.Onboarding -> copy(
                route = AuthenticationRoute.ONBOARDING,
                password = "",
                isLoading = false,
            )

            is LoginOutcome.MfaRequired -> copy(
                route = AuthenticationRoute.MFA,
                password = "",
                mfaChallenge = outcome.challenge,
                mfaMethod = outcome.challenge.allowedMethods.firstOrNull(),
                mfaCode = "",
                isLoading = false,
            )
        }

    private fun AuthenticationUiState.authenticated(
        user: com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticatedUser,
    ): AuthenticationUiState = copy(
        route = AuthenticationRoute.AUTHENTICATED,
        password = "",
        mfaChallenge = null,
        mfaCode = "",
        authenticatedUser = user,
        isLoading = false,
    )

    private fun captchaReady(state: AuthenticationUiState): Boolean {
        if (!state.captchaRequired) return true
        if (state.captchaSiteKey.isNullOrBlank()) {
            showError("CAPTCHA is enabled but this deployment did not provide a site key.")
            return false
        }
        if (state.captchaToken.isNullOrBlank()) {
            showError("Complete the CAPTCHA challenge first.")
            return false
        }
        return true
    }

    private fun showError(message: String) = update {
        copy(isLoading = false, errorMessage = message, successMessage = null)
    }

    private inline fun update(transform: AuthenticationUiState.() -> AuthenticationUiState) {
        _uiState.value = _uiState.value.transform()
    }

    override fun onCleared() {
        operationJob?.cancel()
        operationController.dispose()
        super.onCleared()
    }
}
