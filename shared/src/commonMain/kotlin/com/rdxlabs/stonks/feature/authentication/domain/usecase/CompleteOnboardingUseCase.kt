package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticationSession
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class CompleteOnboardingUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        username: String,
    ): OperationResult<AuthenticationSession.Authenticated> {
        val normalizedUsername = username.trim()
        if (normalizedUsername.isEmpty()) return AuthenticationValidation.failure("Enter a username.")
        return repository.completeOnboarding(deployment, normalizedUsername)
    }
}
