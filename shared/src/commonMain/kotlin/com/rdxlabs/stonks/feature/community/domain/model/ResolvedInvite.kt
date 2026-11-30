package com.rdxlabs.stonks.feature.community.domain.model

import com.rdxlabs.stonks.feature.gateway.domain.model.FileReference

public sealed interface ResolvedInvite {
    public val code: String
    public val channelId: String?
    public val channelName: String?
    public val channelDescription: String?
    public val creatorName: String?
    public val creatorAvatar: FileReference?

    public data class Server(
        override val code: String,
        val serverId: String,
        val serverName: String,
        val serverIcon: FileReference?,
        val serverBanner: FileReference?,
        override val channelId: String?,
        override val channelName: String?,
        override val channelDescription: String?,
        override val creatorName: String?,
        override val creatorAvatar: FileReference?,
        val memberCount: Long,
    ) : ResolvedInvite

    public data class Group(
        override val code: String,
        override val channelId: String,
        override val channelName: String,
        override val channelDescription: String?,
        override val creatorName: String,
        override val creatorAvatar: FileReference?,
    ) : ResolvedInvite
}
