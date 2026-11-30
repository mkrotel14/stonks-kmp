package com.rdxlabs.stonks.feature.settings.preferences.domain.validation

import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences

public object ClientPreferencesValidator {
    public fun validate(preferences: ClientPreferences): List<ClientPreferencesValidationIssue> = buildList {
        val accent = preferences.appearance.accent.value
        if (accent.length != 7 || accent.firstOrNull() != '#' || accent.drop(1).any { !it.isAsciiHexDigit() }) {
            add(issue("appearance.accent", "must be a six-digit hexadecimal colour beginning with #"))
        }
        if (preferences.media.microphoneVolume !in 0..200) {
            add(issue("media.microphoneVolume", "must be between 0 and 200"))
        }
        if (preferences.media.outputVolume !in 0..200) {
            add(issue("media.outputVolume", "must be between 0 and 200"))
        }
        if (preferences.soundboard.volume !in 0..100) {
            add(issue("soundboard.volume", "must be between 0 and 100"))
        }
        preferences.notifications.channelMutes.forEach { (channelId, mute) ->
            if (mute.untilEpochMilliseconds != null && mute.untilEpochMilliseconds < 0) {
                add(issue("notifications.channelMutes[$channelId]", "must use a non-negative epoch millisecond value"))
            }
        }
    }

    private fun issue(field: String, message: String): ClientPreferencesValidationIssue =
        ClientPreferencesValidationIssue(field, message)

    private fun Char.isAsciiHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
