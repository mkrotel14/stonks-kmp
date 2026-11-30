package com.rdxlabs.stonks.feature.gateway.domain.model

public data class Category(
    val id: String,
    val title: String,
    val channelIds: List<String>,
)
