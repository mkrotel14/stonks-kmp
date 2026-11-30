package com.rdxlabs.stonks.feature.permission.domain.model

public data class PermissionSet(val rawValue: Long) {
    init {
        require(rawValue >= 0) { "Permission bits must not be negative." }
        require(rawValue and ALL_SAFE_MASK == rawValue) { "Permission bits exceed the supported safe range." }
    }

    public operator fun contains(permission: Permission): Boolean = rawValue and permission.mask == permission.mask

    public fun containsAll(vararg permissions: Permission): Boolean =
        permissions.all { permission -> permission in this }

    public fun with(permission: Permission): PermissionSet = fromRaw(rawValue or permission.mask)

    public fun without(permission: Permission): PermissionSet = fromRaw(rawValue and permission.mask.inv())

    public fun apply(allow: Long, deny: Long): PermissionSet =
        fromRaw((rawValue or allow) and deny.inv())

    public companion object {
        public const val ALL_SAFE_MASK: Long = 0x000f_ffff_ffff_ffffL

        public val NONE: PermissionSet = PermissionSet(0)
        public val ALL_SAFE: PermissionSet = PermissionSet(ALL_SAFE_MASK)
        public val VIEW_ONLY: PermissionSet = of(Permission.VIEW_CHANNEL, Permission.READ_MESSAGE_HISTORY)
        public val DIRECT_MESSAGE: PermissionSet = of(
            Permission.VIEW_CHANNEL,
            Permission.READ_MESSAGE_HISTORY,
            Permission.SEND_MESSAGE,
            Permission.INVITE_OTHERS,
            Permission.SEND_EMBEDS,
            Permission.UPLOAD_FILES,
            Permission.CONNECT,
            Permission.SPEAK,
            Permission.VIDEO,
            Permission.LISTEN,
            Permission.REACT,
            Permission.MANAGE_CHANNEL,
        )

        public fun fromRaw(rawValue: Long): PermissionSet =
            if (rawValue < 0) NONE else PermissionSet(rawValue and ALL_SAFE_MASK)

        public fun of(vararg permissions: Permission): PermissionSet = fromRaw(
            permissions.fold(0L) { bits, permission -> bits or permission.mask },
        )
    }
}
