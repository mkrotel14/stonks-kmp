package com.rdxlabs.stonks.feature.messaging.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessageDraftRepository

public class DeleteAllMessageDraftsForUserUseCase(private val repository: MessageDraftRepository) {
    public suspend operator fun invoke(deploymentUrl: String, userId: String): OperationResult<Unit> =
        repository.deleteAllForUser(deploymentUrl, userId)
}
