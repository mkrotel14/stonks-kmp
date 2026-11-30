package com.rdxlabs.stonks.feature.authentication.domain.usecase

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult

internal object AuthenticationValidation {
    fun failure(message: String): OperationResult.Failure = OperationResult.Failure(
        AppError(AppErrorCode.INVALID_INPUT, message, retryable = false),
    )
}
