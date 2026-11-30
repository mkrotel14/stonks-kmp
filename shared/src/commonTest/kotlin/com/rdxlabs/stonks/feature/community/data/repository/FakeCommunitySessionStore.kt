package com.rdxlabs.stonks.feature.community.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore

internal class FakeCommunitySessionStore : SecureSessionStore {
    val credentials = mutableMapOf<String, SessionCredential>()
    val readKeys = mutableListOf<String>()
    val removedKeys = mutableListOf<String>()
    var readFailure: Throwable? = null
    var removeFailure: Throwable? = null

    override suspend fun read(deploymentKey: String): SessionCredential? {
        readKeys += deploymentKey
        readFailure?.let { throw it }
        return credentials[deploymentKey]
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        credentials[deploymentKey] = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removedKeys += deploymentKey
        removeFailure?.let { throw it }
        credentials.remove(deploymentKey)
    }
}
