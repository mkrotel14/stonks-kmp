package com.rdxlabs.stonks.feature.notification.domain.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationDecision
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationEvaluationInput
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationSuppressionReason
import com.rdxlabs.stonks.feature.notification.domain.repository.NotificationReceiptStore
import com.rdxlabs.stonks.feature.notification.domain.service.NotificationFixtures
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class EvaluateMessageNotificationUseCaseTest {
    @Test
    fun policySuppressionIsReturnedWithoutClaimingAReceipt() = runTest {
        val receipts = RecordingReceiptStore()
        val useCase = EvaluateMessageNotificationUseCase(receipts)
        val input = input(
            preferences = NotificationPreferences(desktopNotifications = false),
        )

        val decision = useCase("https://api.example", input).success()

        assertEquals(
            NotificationSuppressionReason.DESKTOP_NOTIFICATIONS_DISABLED,
            assertIs<NotificationDecision.Suppress>(decision).reason,
        )
        assertEquals(emptyList(), receipts.claims)
    }

    @Test
    fun duplicateGatewayAndPushCandidatesProduceOnlyOneDeliverableDecision() = runTest {
        val receipts = RecordingReceiptStore()
        val useCase = EvaluateMessageNotificationUseCase(receipts)
        val gatewayCandidate = input()
        val pushCandidate = input()

        assertIs<NotificationDecision.Notify>(useCase("https://api.example", gatewayCandidate).success())
        assertEquals(
            NotificationSuppressionReason.DUPLICATE,
            assertIs<NotificationDecision.Suppress>(
                useCase("https://api.example", pushCandidate).success(),
            ).reason,
        )
        assertEquals(
            listOf(
                ReceiptIdentity("https://api.example", NotificationFixtures.CURRENT_USER_ID, "message"),
                ReceiptIdentity("https://api.example", NotificationFixtures.CURRENT_USER_ID, "message"),
            ),
            receipts.claims,
        )
    }

    @Test
    fun receiptStorageFailureIsReturnedInsteadOfDelivering() = runTest {
        val failure = OperationResult.Failure(
            AppError(AppErrorCode.STORAGE_FAILURE, "unavailable", retryable = true),
        )
        val useCase = EvaluateMessageNotificationUseCase(RecordingReceiptStore(claimFailure = failure))

        assertEquals(failure, useCase("deployment", input()))
    }

    private fun input(
        preferences: NotificationPreferences = NotificationPreferences(),
    ): NotificationEvaluationInput = NotificationEvaluationInput(
        message = NotificationFixtures.message(),
        snapshot = NotificationFixtures.snapshot(),
        preferences = preferences,
        nowEpochMilliseconds = NotificationFixtures.NOW,
    )

    private fun <T> OperationResult<T>.success(): T = assertIs<OperationResult.Success<T>>(this).value
}

private data class ReceiptIdentity(
    val deploymentApiUrl: String,
    val userId: String,
    val messageId: String,
)

private class RecordingReceiptStore(
    private val claimFailure: OperationResult.Failure? = null,
) : NotificationReceiptStore {
    val claims = mutableListOf<ReceiptIdentity>()
    private val claimed = mutableSetOf<ReceiptIdentity>()

    override suspend fun claim(
        deploymentApiUrl: String,
        userId: String,
        messageId: String,
    ): OperationResult<Boolean> {
        claimFailure?.let { return it }
        val identity = ReceiptIdentity(deploymentApiUrl, userId, messageId)
        claims += identity
        return OperationResult.Success(claimed.add(identity))
    }

    override suspend fun clear(deploymentApiUrl: String, userId: String): OperationResult<Unit> =
        OperationResult.Success(Unit)
}
