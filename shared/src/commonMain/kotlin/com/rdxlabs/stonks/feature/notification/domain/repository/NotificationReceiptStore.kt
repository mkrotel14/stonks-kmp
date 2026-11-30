package com.rdxlabs.stonks.feature.notification.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult

public interface NotificationReceiptStore {
    /**
     * Atomically records [messageId] for this deployment API and user.
     *
     * Returns `true` only to the first successful claimant while the receipt remains in the bounded
     * recent-delivery deduplication window. This contract does not promise eternal deduplication.
     */
    public suspend fun claim(
        deploymentApiUrl: String,
        userId: String,
        messageId: String,
    ): OperationResult<Boolean>

    /** Unconditionally removes persisted receipts for this deployment and user, including corrupt state. */
    public suspend fun clear(
        deploymentApiUrl: String,
        userId: String,
    ): OperationResult<Unit>
}
