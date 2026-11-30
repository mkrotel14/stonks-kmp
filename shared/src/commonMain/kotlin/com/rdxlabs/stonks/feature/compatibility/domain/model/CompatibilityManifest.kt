package com.rdxlabs.stonks.feature.compatibility.domain.model

public data class CompatibilityManifest(
    val minimumAndroidAppVersion: String,
    val minimumIosAppVersion: String,
    val minimumLinuxAppVersion: String,
    val minimumCoreMajor: Int,
    val recommendedCoreVersion: String,
)
