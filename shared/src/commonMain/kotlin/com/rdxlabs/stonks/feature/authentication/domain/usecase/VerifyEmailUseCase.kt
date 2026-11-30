package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class VerifyEmailUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(deployment: Deployment, code: String): OperationResult<Unit> {
        val normalizedCode = code.trim()
        if (normalizedCode.isEmpty()) return AuthenticationValidation.failure("Enter the verification code.")
        if (normalizedCode == "." || normalizedCode == "..") {
            return AuthenticationValidation.failure("The verification code could not be accepted.")
        }
        return repository.verifyEmail(deployment, normalizedCode)
    }
}
