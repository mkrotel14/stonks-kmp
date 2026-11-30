package com.rdxlabs.stonks.feature.settings.account.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore

internal class FakeAccountSecuritySessionStore : SecureSessionStore {
    val credentials = mutableMapOf<String, SessionCredential>()
    var readFailure: Throwable? = null
    var removeFailure: Throwable? = null
    var removeCount: Int = 0
    var writeCount: Int = 0

    override suspend fun read(deploymentKey: String): SessionCredential? {
        readFailure?.let { throw it }
        return credentials[deploymentKey]
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        writeCount++
        credentials[deploymentKey] = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removeFailure?.let { throw it }
        removeCount++
        credentials.remove(deploymentKey)
    }
}
