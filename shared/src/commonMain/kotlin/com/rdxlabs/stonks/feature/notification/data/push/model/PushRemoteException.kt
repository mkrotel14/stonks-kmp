package com.rdxlabs.stonks.feature.notification.data.push.model

import com.rdxlabs.stonks.core.error.AppError

internal class PushRemoteException(
    val error: AppError,
    val rejection: PushSessionRejection = PushSessionRejection.OTHER,
) : Exception(error.message)
