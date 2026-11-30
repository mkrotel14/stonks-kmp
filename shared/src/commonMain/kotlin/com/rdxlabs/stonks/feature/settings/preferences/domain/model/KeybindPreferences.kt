package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class KeybindPreferences(
    val previousChannel: String = "Alt+ArrowUp",
    val nextChannel: String = "Alt+ArrowDown",
    val previousServer: String = "Control+Alt+ArrowUp",
    val nextServer: String = "Control+Alt+ArrowDown",
    val focusComposer: String = "Control+K",
    val jumpToLatest: String = "Escape",
    val markServerRead: String = "Shift+Escape",
    val toggleSearch: String = "Control+F",
    val togglePins: String = "Control+Shift+P",
    val uploadAttachment: String = "Control+U",
    val toggleMute: String = "Control+Shift+M",
    val toggleDeafen: String = "Control+Shift+D",
)
