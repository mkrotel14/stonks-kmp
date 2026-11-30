package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountEmailRequest
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class RequestPasswordResetUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        email: String,
        captcha: String? = null,
    ): OperationResult<Unit> {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) return AuthenticationValidation.failure("Enter your email address.")
        return repository.requestPasswordReset(
            deployment,
            AccountEmailRequest(normalizedEmail, captcha.normalizedOptional(preserveWhitespace = true)),
        )
    }
}
