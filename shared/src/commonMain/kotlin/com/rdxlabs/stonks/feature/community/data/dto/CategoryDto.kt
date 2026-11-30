package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class CategoryDto(
    val id: String,
    val title: String,
    val channels: List<String> = emptyList(),
)
