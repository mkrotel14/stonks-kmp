package com.rdxlabs.stonks.feature.permission.domain.model

public sealed class PermissionDecision {
    public data class Allowed(val permissions: EffectivePermissions) : PermissionDecision()

    public data class Denied(val permissions: EffectivePermissions) : PermissionDecision()

    public data class Unavailable(val reason: PermissionUnavailableReason) : PermissionDecision()
}
