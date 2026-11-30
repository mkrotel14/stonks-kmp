package com.rdxlabs.stonks.feature.notification.domain.model

import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.messaging.domain.model.Message
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences

public data class NotificationEvaluationInput(
    val message: Message,
    val snapshot: GatewaySnapshot,
    val preferences: NotificationPreferences,
    val nowEpochMilliseconds: Long,
)
