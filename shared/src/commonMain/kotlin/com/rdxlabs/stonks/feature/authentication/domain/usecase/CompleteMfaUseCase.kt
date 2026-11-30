package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.authentication.domain.model.LoginOutcome
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaMethod
import com.rdxlabs.stonks.feature.authentication.domain.model.MfaSubmission
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

public class CompleteMfaUseCase(
    private val repository: AuthenticationRepository,
) {
    public suspend operator fun invoke(
        deployment: Deployment,
        ticket: String,
        method: MfaMethod,
        code: String,
    ): OperationResult<LoginOutcome> {
        val normalizedTicket = ticket.trim()
        if (normalizedTicket.isEmpty()) return AuthenticationValidation.failure("The MFA challenge is invalid.")
        if (code.trim().isEmpty()) return AuthenticationValidation.failure("Enter your authentication code.")
        return repository.completeMfa(deployment, MfaSubmission(normalizedTicket, method, code))
    }
}
