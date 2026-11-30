package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class KeybindPreferencesPatch(
    val previousChannel: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val nextChannel: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val previousServer: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val nextServer: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val focusComposer: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val jumpToLatest: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val markServerRead: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val toggleSearch: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val togglePins: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val uploadAttachment: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val toggleMute: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val toggleDeafen: PreferenceUpdate<String> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: KeybindPreferences): KeybindPreferences = value.copy(
        previousChannel = previousChannel.resolve(value.previousChannel),
        nextChannel = nextChannel.resolve(value.nextChannel),
        previousServer = previousServer.resolve(value.previousServer),
        nextServer = nextServer.resolve(value.nextServer),
        focusComposer = focusComposer.resolve(value.focusComposer),
        jumpToLatest = jumpToLatest.resolve(value.jumpToLatest),
        markServerRead = markServerRead.resolve(value.markServerRead),
        toggleSearch = toggleSearch.resolve(value.toggleSearch),
        togglePins = togglePins.resolve(value.togglePins),
        uploadAttachment = uploadAttachment.resolve(value.uploadAttachment),
        toggleMute = toggleMute.resolve(value.toggleMute),
        toggleDeafen = toggleDeafen.resolve(value.toggleDeafen),
    )
}
