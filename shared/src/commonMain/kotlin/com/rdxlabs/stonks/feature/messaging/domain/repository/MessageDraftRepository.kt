package com.rdxlabs.stonks.feature.messaging.domain.repository

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraft
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraftKey

public interface MessageDraftRepository {
    public suspend fun get(key: MessageDraftKey): OperationResult<MessageDraft?>
    public suspend fun save(draft: MessageDraft): OperationResult<Unit>
    public suspend fun delete(key: MessageDraftKey): OperationResult<Unit>
    public suspend fun deleteAllForUser(deploymentUrl: String, userId: String): OperationResult<Unit>
}
