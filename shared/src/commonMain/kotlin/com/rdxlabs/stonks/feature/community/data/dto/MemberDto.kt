@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class MemberDto(
    @SerialName("_id") @JsonNames("id") val id: MemberIdDto,
    val nickname: String? = null,
    val pronouns: String? = null,
    val avatar: FileReferenceDto? = null,
    val roles: List<String> = emptyList(),
    val timeout: String? = null,
    @SerialName("joined_at") @JsonNames("joinedAt") val joinedAt: String? = null,
)
