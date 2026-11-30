package com.rdxlabs.stonks.feature.settings.privacy.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.TrustedDomainRepository

public class GetTrustedDomainsUseCase(
    private val repository: TrustedDomainRepository,
) {
    public suspend operator fun invoke(): OperationResult<List<String>> = repository.getAll()
}
