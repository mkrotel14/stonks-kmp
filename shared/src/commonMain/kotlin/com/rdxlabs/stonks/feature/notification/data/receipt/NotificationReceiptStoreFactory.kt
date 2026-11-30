package com.rdxlabs.stonks.feature.notification.data.receipt

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.notification.domain.repository.NotificationReceiptStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.Json

public object NotificationReceiptStoreFactory {
    private val mutex = Mutex()

    /**
     * Creates a durable recent-delivery deduplication store.
     *
     * The newest 1,000 claims are retained per deployment and user. Once an older receipt falls
     * outside that bounded window, its message can be claimed again; this is not eternal deduplication.
     * Factory-created stores share an in-process lock so instances using the same [store] claim atomically.
     */
    public fun create(store: KeyValueStore): NotificationReceiptStore = DefaultNotificationReceiptStore(
        store = store,
        json = Json {
            encodeDefaults = true
            explicitNulls = false
            ignoreUnknownKeys = true
        },
        mutex = mutex,
    )
}
