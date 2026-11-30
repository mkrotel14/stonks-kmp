package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.PasswordResetConfirmation
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class ConfirmPasswordResetUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        token: String,
        password: String,
        removeSessions: Boolean,
    ): OperationResult<Unit> {
        val normalizedToken = token.trim()
        if (normalizedToken.isEmpty()) return AuthenticationValidation.failure("Enter the reset token.")
        if (password.trim().isEmpty()) return AuthenticationValidation.failure("Enter a new password.")
        return repository.confirmPasswordReset(
            deployment,
            PasswordResetConfirmation(normalizedToken, password, removeSessions),
        )
    }
}
