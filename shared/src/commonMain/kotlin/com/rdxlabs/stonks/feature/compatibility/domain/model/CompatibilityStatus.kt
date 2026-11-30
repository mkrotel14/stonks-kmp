package com.rdxlabs.stonks.feature.compatibility.domain.model

public data class CompatibilityStatus(
    val requirement: UpdateRequirement,
    val minimumAppVersion: String,
    val recommendedCoreVersion: String,
)
