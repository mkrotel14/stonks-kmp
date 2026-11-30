package com.rdxlabs.stonks.feature.settings.preferences.data.mapper

import com.rdxlabs.stonks.feature.settings.preferences.data.dto.StoredChannelMuteDto
import com.rdxlabs.stonks.feature.settings.preferences.data.dto.StoredClientPreferencesDto
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.AccentColor
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.AppearancePreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelMute
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelNotificationMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.DateFormat
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.DesktopPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.KeybindPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.LocalizationPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.MediaPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.MediaQuality
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NoiseSuppressionMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PrivacyPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.SoundboardPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.Theme
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.TimeFormat

internal object StoredClientPreferencesMapper {
    const val CURRENT_SCHEMA_VERSION: Int = 2

    fun toDomain(dto: StoredClientPreferencesDto): ClientPreferences {
        require(dto.schemaVersion == CURRENT_SCHEMA_VERSION) { "Unsupported preferences schema." }
        return ClientPreferences(
            appearance = AppearancePreferences(
                theme = dto.theme.toTheme(), accent = AccentColor(dto.accent),
                compactMode = dto.compactMode, reducedMotion = dto.reducedMotion,
            ),
            notifications = NotificationPreferences(
                desktopNotifications = dto.desktopNotifications,
                notificationSounds = dto.notificationSounds,
                directMessageSounds = dto.directMessageSounds,
                serverMessageSounds = dto.serverMessageSounds,
                mentionSounds = dto.mentionSounds,
                callSounds = dto.callSounds,
                mentionsOnly = dto.mentionsOnly,
                channelNotificationModes = dto.channelNotificationModes.mapValues { it.value.toNotificationMode() },
                channelMutes = dto.channelMutes.mapValues { ChannelMute(it.value.until) },
                showNotificationContent = dto.showNotificationContent,
            ),
            privacy = PrivacyPreferences(dto.sendTypingIndicators, dto.warnExternalLinks, dto.displayEmbeds),
            localization = LocalizationPreferences(
                dto.language,
                dto.dateFormat.toDateFormat(),
                dto.timeFormat.toTimeFormat()
            ),
            media = MediaPreferences(
                inputDevice = dto.inputDevice, outputDevice = dto.outputDevice, videoDevice = dto.videoDevice,
                cameraQuality = dto.cameraQuality.toQuality(), alwaysAskCameraQuality = dto.alwaysAskCameraQuality,
                microphoneVolume = dto.microphoneVolume, outputVolume = dto.outputVolume,
                noiseSuppressionMode = dto.noiseSuppressionMode.toNoiseSuppression(),
                echoCancellation = dto.echoCancellation, automaticGainControl = dto.automaticGainControl,
                screenShareQuality = dto.screenShareQuality.toQuality(), screenShareAudio = dto.screenShareAudio,
                alwaysAskScreenShareQuality = dto.alwaysAskScreenShareQuality,
            ),
            soundboard = SoundboardPreferences(dto.soundboardVolume, dto.joinSoundboardClipId),
            desktop = DesktopPreferences(
                dto.startWithComputer, dto.startMinimized, dto.minimizeToTray, dto.spellcheck,
                dto.developerMode, dto.hardwareAcceleration,
            ),
            keybinds = dto.keybinds.toKeybinds(),
        )
    }

    fun toDto(value: ClientPreferences): StoredClientPreferencesDto = StoredClientPreferencesDto(
        schemaVersion = CURRENT_SCHEMA_VERSION,
        theme = value.appearance.theme.wireValue(),
        accent = value.appearance.accent.value,
        compactMode = value.appearance.compactMode,
        reducedMotion = value.appearance.reducedMotion,
        desktopNotifications = value.notifications.desktopNotifications,
        notificationSounds = value.notifications.notificationSounds,
        directMessageSounds = value.notifications.directMessageSounds,
        serverMessageSounds = value.notifications.serverMessageSounds,
        mentionSounds = value.notifications.mentionSounds,
        callSounds = value.notifications.callSounds,
        mentionsOnly = value.notifications.mentionsOnly,
        channelNotificationModes = value.notifications.channelNotificationModes.mapValues { it.value.wireValue() },
        channelMutes = value.notifications.channelMutes.mapValues { StoredChannelMuteDto(it.value.untilEpochMilliseconds) },
        showNotificationContent = value.notifications.showNotificationContent,
        sendTypingIndicators = value.privacy.sendTypingIndicators,
        warnExternalLinks = value.privacy.warnExternalLinks,
        displayEmbeds = value.privacy.displayEmbeds,
        language = value.localization.language,
        dateFormat = value.localization.dateFormat.wireValue(),
        timeFormat = value.localization.timeFormat.wireValue(),
        inputDevice = value.media.inputDevice,
        outputDevice = value.media.outputDevice,
        videoDevice = value.media.videoDevice,
        cameraQuality = value.media.cameraQuality.wireValue(),
        alwaysAskCameraQuality = value.media.alwaysAskCameraQuality,
        microphoneVolume = value.media.microphoneVolume,
        outputVolume = value.media.outputVolume,
        noiseSuppressionMode = value.media.noiseSuppressionMode.wireValue(),
        echoCancellation = value.media.echoCancellation,
        automaticGainControl = value.media.automaticGainControl,
        screenShareQuality = value.media.screenShareQuality.wireValue(),
        screenShareAudio = value.media.screenShareAudio,
        alwaysAskScreenShareQuality = value.media.alwaysAskScreenShareQuality,
        soundboardVolume = value.soundboard.volume,
        joinSoundboardClipId = value.soundboard.joinClipId,
        startWithComputer = value.desktop.startWithComputer,
        startMinimized = value.desktop.startMinimized,
        minimizeToTray = value.desktop.minimizeToTray,
        spellcheck = value.desktop.spellcheck,
        developerMode = value.desktop.developerMode,
        hardwareAcceleration = value.desktop.hardwareAcceleration,
        keybinds = value.keybinds.toMap(),
    )

    private fun String.toTheme(): Theme = when (this) {
        "light" -> Theme.LIGHT
        "dark" -> Theme.DARK
        "system" -> Theme.SYSTEM
        else -> invalid("theme")
    }

    private fun Theme.wireValue(): String = when (this) {
        Theme.LIGHT -> "light"
        Theme.DARK -> "dark"
        Theme.SYSTEM -> "system"
    }

    private fun String.toNotificationMode(): ChannelNotificationMode = when (this) {
        "all" -> ChannelNotificationMode.ALL
        "mention" -> ChannelNotificationMode.MENTION
        "none" -> ChannelNotificationMode.NONE
        else -> invalid("channel notification mode")
    }

    private fun ChannelNotificationMode.wireValue(): String = name.lowercase()

    private fun String.toDateFormat(): DateFormat = when (this) {
        "day-first" -> DateFormat.DAY_FIRST
        "month-first" -> DateFormat.MONTH_FIRST
        "year-first" -> DateFormat.YEAR_FIRST
        else -> invalid("date format")
    }

    private fun DateFormat.wireValue(): String = name.lowercase().replace('_', '-')

    private fun String.toTimeFormat(): TimeFormat = when (this) {
        "12-hour" -> TimeFormat.TWELVE_HOUR
        "24-hour" -> TimeFormat.TWENTY_FOUR_HOUR
        else -> invalid("time format")
    }

    private fun TimeFormat.wireValue(): String = if (this == TimeFormat.TWELVE_HOUR) "12-hour" else "24-hour"

    private fun String.toQuality(): MediaQuality = when (this) {
        "720p30" -> MediaQuality.P720_30
        "1080p30" -> MediaQuality.P1080_30
        "1080p60" -> MediaQuality.P1080_60
        else -> invalid("media quality")
    }

    private fun MediaQuality.wireValue(): String = when (this) {
        MediaQuality.P720_30 -> "720p30"
        MediaQuality.P1080_30 -> "1080p30"
        MediaQuality.P1080_60 -> "1080p60"
    }

    private fun String.toNoiseSuppression(): NoiseSuppressionMode = when (this) {
        "disabled" -> NoiseSuppressionMode.DISABLED
        "rnnoise" -> NoiseSuppressionMode.RNNOISE
        else -> invalid("noise suppression mode")
    }

    private fun NoiseSuppressionMode.wireValue(): String = name.lowercase()

    private fun Map<String, String>.toKeybinds(): KeybindPreferences {
        require(keys == KEYBIND_ACTIONS) { "Invalid keybind actions." }
        return KeybindPreferences(
            previousChannel = getValue("previousChannel"), nextChannel = getValue("nextChannel"),
            previousServer = getValue("previousServer"), nextServer = getValue("nextServer"),
            focusComposer = getValue("focusComposer"), jumpToLatest = getValue("jumpToLatest"),
            markServerRead = getValue("markServerRead"), toggleSearch = getValue("toggleSearch"),
            togglePins = getValue("togglePins"), uploadAttachment = getValue("uploadAttachment"),
            toggleMute = getValue("toggleMute"), toggleDeafen = getValue("toggleDeafen"),
        )
    }

    private fun KeybindPreferences.toMap(): Map<String, String> = linkedMapOf(
        "previousChannel" to previousChannel, "nextChannel" to nextChannel,
        "previousServer" to previousServer, "nextServer" to nextServer,
        "focusComposer" to focusComposer, "jumpToLatest" to jumpToLatest,
        "markServerRead" to markServerRead, "toggleSearch" to toggleSearch,
        "togglePins" to togglePins, "uploadAttachment" to uploadAttachment,
        "toggleMute" to toggleMute, "toggleDeafen" to toggleDeafen,
    )

    private fun invalid(field: String): Nothing = throw IllegalArgumentException("Invalid $field.")

    private val KEYBIND_ACTIONS: Set<String> = setOf(
        "previousChannel", "nextChannel", "previousServer", "nextServer", "focusComposer", "jumpToLatest",
        "markServerRead", "toggleSearch", "togglePins", "uploadAttachment", "toggleMute", "toggleDeafen",
    )
}
