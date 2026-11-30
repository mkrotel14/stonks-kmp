package com.rdxlabs.stonks.feature.community.domain.model

public data class ChannelCreateRequest(
    val kind: ChannelKind,
    val name: String,
    val description: String? = null,
    val nsfw: Boolean? = null,
)
