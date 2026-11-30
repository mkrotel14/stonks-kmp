package com.rdxlabs.stonks.feature.settings.account.domain.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.settings.account.domain.validation.AccountSecurityValidationIssue

internal object AccountSecurityUseCaseValidation {
    fun failure(issues: List<AccountSecurityValidationIssue>): OperationResult.Failure = OperationResult.Failure(
        AppError(
            code = AppErrorCode.INVALID_INPUT,
            message = issues.joinToString("; ") { "${it.field} ${it.message}" },
            retryable = false,
        ),
    )
}
