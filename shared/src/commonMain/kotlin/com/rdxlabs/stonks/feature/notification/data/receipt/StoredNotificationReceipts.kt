package com.rdxlabs.stonks.feature.notification.data.receipt

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredNotificationReceipts(
    val schemaVersion: Int = SCHEMA_VERSION,
    val messageIds: List<String> = emptyList(),
) {
    companion object {
        const val SCHEMA_VERSION: Int = 1
    }
}
