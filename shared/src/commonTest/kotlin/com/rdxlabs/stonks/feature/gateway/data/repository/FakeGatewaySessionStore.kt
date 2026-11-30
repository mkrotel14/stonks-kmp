package com.rdxlabs.stonks.feature.gateway.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore

internal class FakeGatewaySessionStore(
    private val credentials: MutableMap<String, SessionCredential> = mutableMapOf(),
) : SecureSessionStore {
    val removedKeys = mutableListOf<String>()
    var readFailure: Throwable? = null

    override suspend fun read(deploymentKey: String): SessionCredential? {
        readFailure?.let { throw it }
        return credentials[deploymentKey]
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        credentials[deploymentKey] = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removedKeys += deploymentKey
        credentials.remove(deploymentKey)
    }
}
