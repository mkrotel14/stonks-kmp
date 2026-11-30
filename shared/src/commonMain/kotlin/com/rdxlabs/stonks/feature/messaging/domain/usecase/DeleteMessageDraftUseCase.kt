package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraftKey
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessageDraftRepository

public class DeleteMessageDraftUseCase(private val repository: MessageDraftRepository) {
    public suspend operator fun invoke(key: MessageDraftKey): OperationResult<Unit> = repository.delete(key)
}
