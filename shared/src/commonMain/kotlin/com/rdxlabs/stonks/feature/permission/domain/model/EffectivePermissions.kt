package com.rdxlabs.stonks.feature.permission.domain.model

public data class EffectivePermissions(
    val values: PermissionSet,
    val scope: PermissionScope,
    val restrictedByTimeout: Boolean,
) {
    public fun allows(permission: Permission): Boolean = permission in values

    public fun allowsAll(vararg permissions: Permission): Boolean = values.containsAll(*permissions)
}
