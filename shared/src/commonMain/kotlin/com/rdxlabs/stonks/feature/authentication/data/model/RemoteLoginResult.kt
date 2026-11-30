package com.rdxlabs.stonks.feature.authentication.data.model

import com.rdxlabs.stonks.feature.authentication.domain.model.MfaChallenge
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential

internal sealed class RemoteLoginResult {
    data class Success(val credential: SessionCredential) : RemoteLoginResult()

    data class MfaRequired(val challenge: MfaChallenge) : RemoteLoginResult()

    data object Disabled : RemoteLoginResult()
}
