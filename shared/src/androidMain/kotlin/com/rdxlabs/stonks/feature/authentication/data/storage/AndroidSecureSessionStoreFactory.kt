package com.rdxlabs.stonks.feature.authentication.data.storage

import android.content.Context
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import kotlinx.coroutines.Dispatchers

/** Creates Android-backed secure session storage without adding Android types to common code. */
public object AndroidSecureSessionStoreFactory {
    @JvmStatic
    public fun create(context: Context): SecureSessionStore {
        val applicationContext = context.applicationContext ?: context
        val preferences = applicationContext.getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE,
        )
        return AndroidKeystoreSecureSessionStore(preferences, Dispatchers.IO)
    }

    private const val PREFERENCES_NAME = "stonks_secure_sessions"
}
