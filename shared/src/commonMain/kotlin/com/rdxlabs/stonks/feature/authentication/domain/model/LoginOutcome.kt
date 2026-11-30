package com.rdxlabs.stonks.feature.authentication.domain.model

public sealed class LoginOutcome {
    public data class Authenticated(val user: AuthenticatedUser) : LoginOutcome()

    public data object Onboarding : LoginOutcome()

    public data class MfaRequired(val challenge: MfaChallenge) : LoginOutcome()
}
