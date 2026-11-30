package com.rdxlabs.stonks.feature.notification.coordination

import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.notification.domain.model.NotificationIntent

public fun interface NotificationPresenter {
    public suspend fun present(intent: NotificationIntent): OperationResult<Unit>
}
