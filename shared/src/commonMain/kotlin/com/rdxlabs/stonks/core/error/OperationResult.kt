package com.rdxlabs.stonks.core.error

public sealed interface OperationResult<out T> {
    public data class Success<T>(val value: T) : OperationResult<T>

    public data class Failure(val error: AppError) : OperationResult<Nothing>
}
