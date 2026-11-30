package com.rdxlabs.stonks.feature.compatibility.domain.model

public data class InstalledClientVersions(
    val platform: ClientPlatform,
    val appVersion: String,
    val coreVersion: String,
    val coreMajor: Int,
)
