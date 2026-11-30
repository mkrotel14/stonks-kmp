package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore

public object AppleSecureSessionStoreFactory {
    private const val DEFAULT_SERVICE_NAME: String = "com.rdxlabs.stonks.authentication.session"

    public fun create(): SecureSessionStore = create(DEFAULT_SERVICE_NAME)

    public fun create(serviceName: String): SecureSessionStore =
        AppleKeychainSecureSessionStore(serviceName)
}
