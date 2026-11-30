package com.rdxlabs.stonks.feature.authentication.domain.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential

public interface SecureSessionStore {
    public suspend fun read(deploymentKey: String): SessionCredential?

    public suspend fun write(deploymentKey: String, credential: SessionCredential)

    public suspend fun remove(deploymentKey: String)
}
