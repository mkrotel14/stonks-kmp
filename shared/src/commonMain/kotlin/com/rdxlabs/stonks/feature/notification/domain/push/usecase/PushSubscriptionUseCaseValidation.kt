package com.rdxlabs.stonks.feature.notification.domain.push.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.notification.domain.push.validation.PushSubscriptionValidationIssue

internal object PushSubscriptionUseCaseValidation {
    fun failure(issues: List<PushSubscriptionValidationIssue>): OperationResult.Failure = OperationResult.Failure(
        AppError(
            code = AppErrorCode.INVALID_INPUT,
            message = issues.joinToString("; ") { "${it.field} ${it.message}" },
            retryable = false,
        ),
    )
}
