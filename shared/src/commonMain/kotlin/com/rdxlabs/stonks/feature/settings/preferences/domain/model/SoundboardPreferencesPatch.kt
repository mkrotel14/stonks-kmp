package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class SoundboardPreferencesPatch(
    val volume: PreferenceUpdate<Int> = PreferenceUpdate.Keep,
    val joinClipId: PreferenceUpdate<String?> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: SoundboardPreferences): SoundboardPreferences = value.copy(
        volume = volume.resolve(value.volume),
        joinClipId = joinClipId.resolve(value.joinClipId),
    )
}
