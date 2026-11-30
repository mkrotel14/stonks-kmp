package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraft
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraftKey
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessageDraftRepository

public class GetMessageDraftUseCase(private val repository: MessageDraftRepository) {
    public suspend operator fun invoke(key: MessageDraftKey): OperationResult<MessageDraft?> = repository.get(key)
}
