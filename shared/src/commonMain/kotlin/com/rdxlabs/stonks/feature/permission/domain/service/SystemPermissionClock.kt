package com.rdxlabs.stonks.feature.permission.domain.service

import kotlinx.datetime.Clock

public object SystemPermissionClock : PermissionClock {
    override fun nowEpochMilliseconds(): Long = Clock.System.now().toEpochMilliseconds()
}
