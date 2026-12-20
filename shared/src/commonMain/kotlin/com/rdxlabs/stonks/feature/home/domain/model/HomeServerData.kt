package com.rdxlabs.stonks.feature.home.domain.model

public data class HomeServerData(
    val id: String,
    val name: String,
    val channels: List<HomeChannelData>,
)
