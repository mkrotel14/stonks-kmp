package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class LocalizationPreferences(
    val language: String = "en",
    val dateFormat: DateFormat = DateFormat.DAY_FIRST,
    val timeFormat: TimeFormat = TimeFormat.TWENTY_FOUR_HOUR,
)
