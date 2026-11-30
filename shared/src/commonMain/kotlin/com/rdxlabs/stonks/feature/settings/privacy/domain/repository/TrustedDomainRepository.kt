package com.rdxlabs.stonks.feature.settings.privacy.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult

public interface TrustedDomainRepository {
    public suspend fun getAll(): OperationResult<List<String>>

    public suspend fun add(host: String): OperationResult<List<String>>

    public suspend fun remove(host: String): OperationResult<List<String>>

    public suspend fun clear(): OperationResult<Unit>
}
