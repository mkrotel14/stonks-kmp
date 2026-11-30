package com.rdxlabs.stonks.feature.settings.profile.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore

internal class FakeProfileSessionStore(
    var credential: SessionCredential? = SessionCredential("token", "session"),
) : SecureSessionStore {
    var reads: Int = 0
    var removes: Int = 0

    override suspend fun read(deploymentKey: String): SessionCredential? {
        reads++
        return credential
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        this.credential = credential
    }

    override suspend fun remove(deploymentKey: String) {
        removes++
        credential = null
    }
}
