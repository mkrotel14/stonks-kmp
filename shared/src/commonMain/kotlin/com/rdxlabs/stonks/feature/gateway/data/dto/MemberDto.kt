package com.rdxlabs.stonks.feature.gateway.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class MemberDto(
    @SerialName("_id") val id: MemberIdDto,
    val nickname: String? = null,
    val pronouns: String? = null,
    val avatar: FileReferenceDto? = null,
    val roles: List<String> = emptyList(),
    val timeout: String? = null,
    @SerialName("joined_at") val joinedAt: String? = null,
)
