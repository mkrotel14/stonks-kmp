package com.rdxlabs.stonks.android.core

import android.content.Context
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** SharedPreferences-backed [KeyValueStore] for non-secret shared-library persistence. */
class SharedPreferencesKeyValueStore(context: Context) : KeyValueStore {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    override suspend fun read(key: String): String? = withContext(Dispatchers.IO) {
        preferences.getString(key, null)
    }

    override suspend fun write(key: String, value: String) {
        withContext(Dispatchers.IO) { preferences.edit().putString(key, value).apply() }
    }

    override suspend fun remove(key: String) {
        withContext(Dispatchers.IO) { preferences.edit().remove(key).apply() }
    }

    private companion object {
        const val PREFERENCES_NAME = "stonks_key_value"
    }
}
