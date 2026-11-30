package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AccountRegistration
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class SignUpUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        email: String,
        password: String,
        invite: String? = null,
        captcha: String? = null,
    ): OperationResult<Unit> {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) return AuthenticationValidation.failure("Enter your email address.")
        if (password.trim().isEmpty()) return AuthenticationValidation.failure("Enter a password.")
        return repository.signUp(
            deployment,
            AccountRegistration(
                email = normalizedEmail,
                password = password,
                invite = invite.normalizedOptional(),
                captcha = captcha.normalizedOptional(preserveWhitespace = true),
            ),
        )
    }
}
