package com.rdxlabs.stonks.feature.settings.privacy.data.model

import com.rdxlabs.stonks.core.error.AppError

internal class SessionRejectionException(
    val rejection: SessionRejection,
    val error: AppError,
) : Exception(error.message)
