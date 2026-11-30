package com.rdxlabs.stonks.feature.settings.privacy.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.TrustedDomainRepository

public class RemoveTrustedDomainUseCase(
    private val repository: TrustedDomainRepository,
) {
    public suspend operator fun invoke(host: String): OperationResult<List<String>> = repository.remove(host)
}
