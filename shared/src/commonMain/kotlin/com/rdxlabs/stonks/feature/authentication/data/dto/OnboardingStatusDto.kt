package com.rdxlabs.stonks.feature.authentication.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class OnboardingStatusDto(
    val onboarding: Boolean,
)
