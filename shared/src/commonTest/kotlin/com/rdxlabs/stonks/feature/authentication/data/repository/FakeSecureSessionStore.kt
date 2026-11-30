package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore

internal class FakeSecureSessionStore : SecureSessionStore {
    private val credentials = mutableMapOf<String, SessionCredential>()

    override suspend fun read(deploymentKey: String): SessionCredential? = credentials[deploymentKey]

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        credentials[deploymentKey] = credential
    }

    override suspend fun remove(deploymentKey: String) {
        credentials.remove(deploymentKey)
    }
}
