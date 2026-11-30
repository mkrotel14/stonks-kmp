package com.rdxlabs.stonks.feature.permission.domain.model

public sealed class PermissionEvaluation {
    public data class Available(val permissions: EffectivePermissions) : PermissionEvaluation()

    public data class Unavailable(val reason: PermissionUnavailableReason) : PermissionEvaluation()
}
