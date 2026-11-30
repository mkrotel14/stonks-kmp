package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class LocalizationPreferencesPatch(
    val language: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val dateFormat: PreferenceUpdate<DateFormat> = PreferenceUpdate.Keep,
    val timeFormat: PreferenceUpdate<TimeFormat> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: LocalizationPreferences): LocalizationPreferences = value.copy(
        language = language.resolve(value.language),
        dateFormat = dateFormat.resolve(value.dateFormat),
        timeFormat = timeFormat.resolve(value.timeFormat),
    )
}
