package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UpdateRoleRequestDto(
    val name: String? = null,
    val colour: String? = null,
    val hoist: Boolean? = null,
    val icon: String? = null,
    val remove: List<String> = emptyList(),
)
