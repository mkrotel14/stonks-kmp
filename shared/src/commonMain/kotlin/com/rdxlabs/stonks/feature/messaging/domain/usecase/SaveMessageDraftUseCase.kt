package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.messaging.domain.model.MessageDraft
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessageDraftRepository

public class SaveMessageDraftUseCase(private val repository: MessageDraftRepository) {
    public suspend operator fun invoke(draft: MessageDraft): OperationResult<Unit> = repository.save(draft)
}
