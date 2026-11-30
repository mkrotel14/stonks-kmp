package com.rdxlabs.stonks.feature.settings.privacy.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredTrustedDomainsDto(
    val hosts: List<String>,
)
