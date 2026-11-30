package com.rdxlabs.stonks.core.error

internal class DataException(
    val error: AppError,
) : IllegalArgumentException(error.message)
