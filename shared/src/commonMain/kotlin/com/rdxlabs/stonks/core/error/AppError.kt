package com.rdxlabs.stonks.core.error

public data class AppError(
    val code: AppErrorCode,
    val message: String,
    val retryable: Boolean,
)
