package com.rdxlabs.stonks.feature.community.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class MemberDirectoryDto(
    val users: List<UserDto> = emptyList(),
    val members: List<MemberDto> = emptyList(),
)
