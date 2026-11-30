package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.EmailPasswordLogin
import com.rdxlabs.stonks.feature.authentication.domain.model.LoginOutcome
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class LoginUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        email: String,
        password: String,
    ): OperationResult<LoginOutcome> {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) return AuthenticationValidation.failure("Enter your email address.")
        if (password.isEmpty()) return AuthenticationValidation.failure("Enter your password.")
        return repository.login(deployment, EmailPasswordLogin(normalizedEmail, password))
    }
}
