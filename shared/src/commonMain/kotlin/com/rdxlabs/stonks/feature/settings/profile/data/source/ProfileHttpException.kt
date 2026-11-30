package com.rdxlabs.stonks.feature.settings.profile.data.source

import com.rdxlabs.stonks.core.error.AppError

internal class ProfileHttpException(
    val error: AppError,
    val authorizationFailure: ProfileAuthorizationFailure,
) : IllegalArgumentException(error.message)
