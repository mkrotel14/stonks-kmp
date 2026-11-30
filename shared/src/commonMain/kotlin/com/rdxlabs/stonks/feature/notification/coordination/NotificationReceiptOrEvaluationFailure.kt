package com.rdxlabs.stonks.feature.notification.coordination

import com.rdxlabs.stonks.core.error.AppError

public sealed interface NotificationReceiptOrEvaluationFailure {
    public data object MissingSnapshot : NotificationReceiptOrEvaluationFailure

    public data class OperationFailed(val error: AppError) : NotificationReceiptOrEvaluationFailure
}
