package com.rdxlabs.stonks.feature.notification.data.push.source

import com.rdxlabs.stonks.feature.notification.data.push.dto.PushSubscriptionDto

internal interface PushRemoteDataSource {
    suspend fun subscribe(apiUrl: String, sessionToken: String, subscription: PushSubscriptionDto)

    suspend fun unsubscribe(apiUrl: String, sessionToken: String)
}
