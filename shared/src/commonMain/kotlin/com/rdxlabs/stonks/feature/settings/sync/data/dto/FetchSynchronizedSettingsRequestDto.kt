package com.rdxlabs.stonks.feature.settings.sync.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class FetchSynchronizedSettingsRequestDto(
    val keys: List<String>,
)
