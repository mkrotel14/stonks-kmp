package com.rdxlabs.stonks.feature.notification.data.receipt

internal object NotificationReceiptStorageKeys {
    private const val PREFIX: String = "notification.receipts.v1"

    fun receipts(deploymentApiUrl: String, userId: String): String = buildString {
        append(PREFIX)
        append('.')
        append(deploymentApiUrl.storageKeyComponent())
        append('.')
        append(userId.storageKeyComponent())
    }

    private fun String.storageKeyComponent(): String = encodeToByteArray().joinToString(separator = "") { byte ->
        byte.toUByte().toString(radix = 16).padStart(2, '0')
    }
}
