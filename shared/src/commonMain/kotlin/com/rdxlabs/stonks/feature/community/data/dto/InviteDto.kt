@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class InviteDto(
    @SerialName("_id") @JsonNames("id", "code") val code: String,
    @SerialName("server") @JsonNames("server_id", "serverId") val serverId: String,
    @SerialName("channel") @JsonNames("channel_id", "channelId") val channelId: String,
    @SerialName("creator") @JsonNames("creator_id", "creatorId") val creatorId: String,
    @SerialName("max_uses") @JsonNames("maxUses", "maximumUses") val maximumUses: Long? = null,
    val uses: Long = 0,
    @SerialName("expires") @JsonNames("expires_at", "expiresAt") val expiresAt: String? = null,
)
