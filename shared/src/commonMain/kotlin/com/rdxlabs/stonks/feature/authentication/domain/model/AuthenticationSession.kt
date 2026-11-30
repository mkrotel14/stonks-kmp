package com.rdxlabs.stonks.feature.authentication.domain.model

public sealed class AuthenticationSession {
    public data class Authenticated(val user: AuthenticatedUser) : AuthenticationSession()

    public data object Onboarding : AuthenticationSession()
}
