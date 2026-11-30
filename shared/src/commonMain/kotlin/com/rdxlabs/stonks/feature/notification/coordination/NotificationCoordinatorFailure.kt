package com.rdxlabs.stonks.feature.notification.coordination

import com.rdxlabs.stonks.core.error.AppError

public sealed interface NotificationCoordinatorFailure {
    public val messageId: String

    public data class SettingsLoad(
        override val messageId: String,
        val error: AppError,
    ) : NotificationCoordinatorFailure

    public data class ReceiptOrEvaluation(
        override val messageId: String,
        val failure: NotificationReceiptOrEvaluationFailure,
    ) : NotificationCoordinatorFailure

    public data class Presentation(
        override val messageId: String,
        val error: AppError,
    ) : NotificationCoordinatorFailure
}
