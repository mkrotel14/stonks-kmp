package com.rdxlabs.stonks.core.persistence

public interface KeyValueStore {
    public suspend fun read(key: String): String?

    public suspend fun write(key: String, value: String)

    public suspend fun remove(key: String)
}
