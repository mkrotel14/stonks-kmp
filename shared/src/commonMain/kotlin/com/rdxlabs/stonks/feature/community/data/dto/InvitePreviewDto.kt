@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class InvitePreviewDto(
    @SerialName("_id") @JsonNames("id", "code") val code: String? = null,
    @SerialName("server_id") @JsonNames("serverId", "server") val serverId: String? = null,
    @SerialName("server_name") @JsonNames("serverName") val serverName: String? = null,
    @SerialName("server_icon") @JsonNames("serverIcon") val serverIcon: FileReferenceDto? = null,
    @SerialName("server_banner") @JsonNames("serverBanner") val serverBanner: FileReferenceDto? = null,
    @SerialName("member_count") @JsonNames("memberCount") val memberCount: Long? = null,
    @SerialName("channel_id") @JsonNames("channelId") val channelId: String? = null,
    @SerialName("channel_name") @JsonNames("channelName") val channelName: String? = null,
    @SerialName("channel_description") @JsonNames("channelDescription") val channelDescription: String? = null,
    @SerialName("user_name") @JsonNames("userName") val userName: String? = null,
    @SerialName("user_avatar") @JsonNames("userAvatar") val userAvatar: FileReferenceDto? = null,
)
