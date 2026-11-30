package com.rdxlabs.stonks.feature.notification.domain.usecase

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationEvaluationInput
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSuppressionReason
import com.rdxlabs.stonks.feature.notification.domain.repository.NotificationReceiptStore
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationPolicy

public class EvaluateMessageNotificationUseCase(
    private val receiptStore: NotificationReceiptStore,
) {
    public suspend operator fun invoke(
        deploymentApiUrl: String,
        input: NotificationEvaluationInput,
    ): OperationResult<NotificationDecision> {
        val decision = NotificationPolicy.evaluate(input)
        if (decision is NotificationDecision.Suppress) return OperationResult.Success(decision)

        return when (
            val claim = receiptStore.claim(
                deploymentApiUrl = deploymentApiUrl,
                userId = input.snapshot.currentUser.id,
                messageId = input.message.id,
            )
        ) {
            is OperationResult.Failure -> claim
            is OperationResult.Success -> OperationResult.Success(
                if (claim.value) {
                    decision
                } else {
                    NotificationDecision.Suppress(NotificationSuppressionReason.DUPLICATE)
                },
            )
        }
    }
}
