package com.rdxlabs.stonks.feature.settings.preferences.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class StoredChannelMuteDto(val until: Long? = null)
