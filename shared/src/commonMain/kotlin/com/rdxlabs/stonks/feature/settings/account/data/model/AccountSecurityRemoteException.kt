package com.rdxlabs.stonks.feature.settings.account.data.model

import com.rdxlabs.stonks.core.error.AppError

internal class AccountSecurityRemoteException(
    val error: AppError,
    val rejection: AccountSecurityRejection,
) : IllegalArgumentException(error.message)
