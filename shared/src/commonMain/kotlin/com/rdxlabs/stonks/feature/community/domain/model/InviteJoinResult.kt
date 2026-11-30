package com.rdxlabs.stonks.feature.community.domain.model

import com.rdxlabs.stonks.feature.gateway.domain.model.Channel
import com.rdxlabs.stonks.feature.gateway.domain.model.Server
import com.rdxlabs.stonks.feature.gateway.domain.model.User

public sealed interface InviteJoinResult {
    public data class ServerCommunity(
        val server: Server,
        val channels: List<Channel>,
    ) : InviteJoinResult

    public data class GroupCommunity(
        val channel: Channel,
        val users: List<User>,
    ) : InviteJoinResult
}
