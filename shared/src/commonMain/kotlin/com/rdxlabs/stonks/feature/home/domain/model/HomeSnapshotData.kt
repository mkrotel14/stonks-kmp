package com.rdxlabs.stonks.feature.home.domain.model

public data class HomeSnapshotData(
    val currentUserId: String,
    val currentUserName: String,
    val directMessages: List<HomeChannelData>,
    val servers: List<HomeServerData>,
    val friends: List<HomeFriendData>,
)
