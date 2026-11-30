package com.rdxlabs.stonks.feature.settings.preferences

import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.settings.preferences.data.persistence.ClientPreferencesStorage
import com.rdxlabs.stonks.feature.settings.preferences.data.repository.ClientPreferencesRepositoryFactory
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.AccentColor
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.AppearancePreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.AppearancePreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelMute
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ChannelNotificationMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.DateFormat
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.DesktopPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.DesktopPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.KeybindPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.KeybindPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.LocalizationPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.LocalizationPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.MediaPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.MediaPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.MediaQuality
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NoiseSuppressionMode
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.NotificationPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PreferenceUpdate
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PrivacyPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.PrivacyPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.SoundboardPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.SoundboardPreferencesPatch
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.Theme
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.TimeFormat
import com.rdxlabs.stonks.feature.settings.preferences.domain.validation.ClientPreferencesValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClientPreferencesTest {
    @Test
    fun defaultsMatchTheCanonicalDesktopContract() {
        val value = ClientPreferences.defaults()

        assertEquals(AppearancePreferences(Theme.DARK, AccentColor("#777cc1"), false, false), value.appearance)
        assertEquals(
            NotificationPreferences(
                desktopNotifications = true, notificationSounds = true, directMessageSounds = true,
                serverMessageSounds = true, mentionSounds = true, callSounds = true, mentionsOnly = false,
                channelNotificationModes = emptyMap(), channelMutes = emptyMap(), showNotificationContent = true,
            ),
            value.notifications,
        )
        assertEquals(PrivacyPreferences(true, true, true), value.privacy)
        assertEquals(
            LocalizationPreferences("en", DateFormat.DAY_FIRST, TimeFormat.TWENTY_FOUR_HOUR),
            value.localization
        )
        assertEquals(
            MediaPreferences(
                inputDevice = "default", outputDevice = "default", videoDevice = "default",
                cameraQuality = MediaQuality.P720_30, alwaysAskCameraQuality = true, microphoneVolume = 35,
                outputVolume = 100, noiseSuppressionMode = NoiseSuppressionMode.RNNOISE,
                echoCancellation = true, automaticGainControl = true,
                screenShareQuality = MediaQuality.P720_30, screenShareAudio = false,
                alwaysAskScreenShareQuality = true,
            ),
            value.media,
        )
        assertEquals(SoundboardPreferences(20, null), value.soundboard)
        assertEquals(DesktopPreferences(false, false, true, true, false, true), value.desktop)
        assertEquals(
            KeybindPreferences(
                previousChannel = "Alt+ArrowUp", nextChannel = "Alt+ArrowDown",
                previousServer = "Control+Alt+ArrowUp", nextServer = "Control+Alt+ArrowDown",
                focusComposer = "Control+K", jumpToLatest = "Escape", markServerRead = "Shift+Escape",
                toggleSearch = "Control+F", togglePins = "Control+Shift+P", uploadAttachment = "Control+U",
                toggleMute = "Control+Shift+M", toggleDeafen = "Control+Shift+D",
            ),
            value.keybinds,
        )
    }

    @Test
    fun fullCanonicalDocumentRoundTripsWithoutLosingFields() = runTest {
        val store = RecordingStore()
        val repository = ClientPreferencesRepositoryFactory.create(store)
        val expected = nonDefaultPreferences()

        assertEquals(expected, assertIs<OperationResult.Success<ClientPreferences>>(repository.replace(expected)).value)
        assertTrue(store.values.getValue(ClientPreferencesStorage.KEY).contains("\"schemaVersion\":2"))
        assertEquals(expected, assertIs<OperationResult.Success<ClientPreferences>>(repository.get()).value)
        assertEquals(setOf(ClientPreferencesStorage.KEY), store.values.keys)
    }

    @Test
    fun validationUsesVerifiedNativeRangesAndAccentShape() {
        val valid = ClientPreferences.defaults().copy(
            appearance = AppearancePreferences(accent = AccentColor("#aBc123")),
            media = MediaPreferences(microphoneVolume = 0, outputVolume = 200),
            soundboard = SoundboardPreferences(volume = 100),
            notifications = NotificationPreferences(
                channelMutes = mapOf(
                    "forever" to ChannelMute(null),
                    "now" to ChannelMute(0)
                )
            ),
        )
        assertTrue(ClientPreferencesValidator.validate(valid).isEmpty())

        val invalid = valid.copy(
            appearance = valid.appearance.copy(accent = AccentColor("＃123456")),
            media = valid.media.copy(microphoneVolume = -1, outputVolume = 201),
            soundboard = valid.soundboard.copy(volume = 101),
            notifications = valid.notifications.copy(channelMutes = mapOf("channel" to ChannelMute(-1))),
        )
        assertEquals(
            listOf(
                "appearance.accent", "media.microphoneVolume", "media.outputVolume", "soundboard.volume",
                "notifications.channelMutes[channel]",
            ),
            ClientPreferencesValidator.validate(invalid).map { it.field },
        )
    }

    @Test
    fun replacementAndPatchValidationReturnInvalidInputWithoutWriting() = runTest {
        val store = RecordingStore()
        val repository = ClientPreferencesRepositoryFactory.create(store)
        val replacement = repository.replace(
            ClientPreferences.defaults().copy(media = MediaPreferences(microphoneVolume = 201)),
        )
        assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(replacement).error.code)
        assertTrue(store.values.isEmpty())

        val patch = repository.update(
            ClientPreferencesPatch(soundboard = SoundboardPreferencesPatch(volume = PreferenceUpdate.Set(-1))),
        )
        assertEquals(AppErrorCode.INVALID_INPUT, assertIs<OperationResult.Failure>(patch).error.code)
        assertTrue(store.values.isEmpty())
    }

    @Test
    fun patchesUpdateEverySectionPreserveOtherValuesAndCanClearSelection() = runTest {
        val store = RecordingStore()
        val repository = ClientPreferencesRepositoryFactory.create(store)
        assertIs<OperationResult.Success<ClientPreferences>>(repository.replace(nonDefaultPreferences()))

        val result = repository.update(
            ClientPreferencesPatch(
                appearance = AppearancePreferencesPatch(theme = PreferenceUpdate.Set(Theme.SYSTEM)),
                notifications = NotificationPreferencesPatch(mentionsOnly = PreferenceUpdate.Set(false)),
                privacy = PrivacyPreferencesPatch(displayEmbeds = PreferenceUpdate.Set(true)),
                localization = LocalizationPreferencesPatch(language = PreferenceUpdate.Set("de")),
                media = MediaPreferencesPatch(outputVolume = PreferenceUpdate.Set(88)),
                soundboard = SoundboardPreferencesPatch(joinClipId = PreferenceUpdate.Set(null)),
                desktop = DesktopPreferencesPatch(spellcheck = PreferenceUpdate.Set(true)),
                keybinds = KeybindPreferencesPatch(toggleMute = PreferenceUpdate.Set("Meta+M")),
            ),
        )
        val updated = assertIs<OperationResult.Success<ClientPreferences>>(result).value
        val original = nonDefaultPreferences()
        assertEquals(Theme.SYSTEM, updated.appearance.theme)
        assertEquals(original.appearance.accent, updated.appearance.accent)
        assertFalse(updated.notifications.mentionsOnly)
        assertEquals(original.notifications.channelMutes, updated.notifications.channelMutes)
        assertTrue(updated.privacy.displayEmbeds)
        assertEquals("de", updated.localization.language)
        assertEquals(DateFormat.YEAR_FIRST, updated.localization.dateFormat)
        assertEquals(88, updated.media.outputVolume)
        assertEquals(original.media.microphoneVolume, updated.media.microphoneVolume)
        assertNull(updated.soundboard.joinClipId)
        assertTrue(updated.desktop.spellcheck)
        assertEquals("Meta+M", updated.keybinds.toggleMute)
        assertEquals(original.keybinds.toggleDeafen, updated.keybinds.toggleDeafen)
    }

    @Test
    fun unversionedLegacyDocumentMigratesWithVolumeFallbackNoiseNormalizationAndDefaults() = runTest {
        val store = RecordingStore().apply {
            values[ClientPreferencesStorage.KEY] = """{
                "theme":"light",
                "outputVolume":73,
                "noiseSuppressionMode":"speex",
                "keybinds":{"toggleMute":"Meta+M"}
            }""".trimIndent()
        }
        val repository = ClientPreferencesRepositoryFactory.create(store)

        val migrated = assertIs<OperationResult.Success<ClientPreferences>>(repository.get()).value
        assertEquals(Theme.LIGHT, migrated.appearance.theme)
        assertEquals(73, migrated.media.outputVolume)
        assertEquals(73, migrated.media.microphoneVolume)
        assertEquals(NoiseSuppressionMode.RNNOISE, migrated.media.noiseSuppressionMode)
        assertEquals("Meta+M", migrated.keybinds.toggleMute)
        assertEquals("Control+Shift+D", migrated.keybinds.toggleDeafen)
        assertEquals(1, store.writes)
        assertTrue(store.values.getValue(ClientPreferencesStorage.KEY).contains("\"schemaVersion\":2"))

        assertIs<OperationResult.Success<ClientPreferences>>(repository.get())
        assertEquals(1, store.writes, "A migrated v2 document must not be rewritten again")
    }

    @Test
    fun legacyMigrationIntentionallyFallsBackFromOutputVolumeWhenMicrophoneVolumeIsAbsent() = runTest {
        val store = RecordingStore().apply {
            values[ClientPreferencesStorage.KEY] = """{
                "schemaVersion":1,
                "outputVolume":64
            }""".trimIndent()
        }

        val migrated = assertIs<OperationResult.Success<ClientPreferences>>(
            ClientPreferencesRepositoryFactory.create(store).get(),
        ).value

        assertEquals(64, migrated.media.outputVolume)
        assertEquals(64, migrated.media.microphoneVolume)
    }

    @Test
    fun versionOneMigrationPrefersMicrophoneVolumeAndPreservesKnownNoiseMode() = runTest {
        val store = RecordingStore().apply {
            values[ClientPreferencesStorage.KEY] = """{
                "schemaVersion":1,
                "microphoneVolume":41,
                "outputVolume":92,
                "noiseSuppressionMode":"disabled"
            }""".trimIndent()
        }
        val migrated = assertIs<OperationResult.Success<ClientPreferences>>(
            ClientPreferencesRepositoryFactory.create(store).get(),
        ).value

        assertEquals(41, migrated.media.microphoneVolume)
        assertEquals(92, migrated.media.outputVolume)
        assertEquals(NoiseSuppressionMode.DISABLED, migrated.media.noiseSuppressionMode)
        assertEquals(1, store.writes)
    }

    @Test
    fun malformedInvalidAndFutureDocumentsAreStorageFailures() = runTest {
        val malformedDocuments = listOf(
            "not-json",
            """{"schemaVersion":"2"}""",
            """{"schemaVersion":2}""",
            """{"schemaVersion":1,"theme":"sepia"}""",
            """{"schemaVersion":1,"microphoneVolume":-1}""",
            """{"schemaVersion":1,"noiseSuppressionMode":7}""",
            """{"schemaVersion":1,"keybinds":{"unknownAction":"Control+X"}}""",
            """{"schemaVersion":3}""",
        )
        malformedDocuments.forEach { document ->
            val store = RecordingStore().apply { values[ClientPreferencesStorage.KEY] = document }
            val result = ClientPreferencesRepositoryFactory.create(store).get()
            assertEquals(
                AppErrorCode.STORAGE_FAILURE,
                assertIs<OperationResult.Failure>(result, "Expected storage failure for $document").error.code,
            )
        }

        val throwingStore = object : KeyValueStore {
            override suspend fun read(key: String): String? = error("disk unavailable")
            override suspend fun write(key: String, value: String): Unit = error("disk unavailable")
            override suspend fun remove(key: String): Unit = error("disk unavailable")
        }
        val repository = ClientPreferencesRepositoryFactory.create(throwingStore)
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(repository.get()).error.code)
        assertEquals(
            AppErrorCode.STORAGE_FAILURE,
            assertIs<OperationResult.Failure>(repository.replace(ClientPreferences.defaults())).error.code,
        )
        assertEquals(AppErrorCode.STORAGE_FAILURE, assertIs<OperationResult.Failure>(repository.reset()).error.code)
    }

    @Test
    fun concurrentPatchesAreAtomicAndDoNotLoseUpdates() = runTest {
        val store = RecordingStore(yieldDuringOperations = true)
        val repository = ClientPreferencesRepositoryFactory.create(store)
        val patches = listOf(
            ClientPreferencesPatch(appearance = AppearancePreferencesPatch(compactMode = PreferenceUpdate.Set(true))),
            ClientPreferencesPatch(media = MediaPreferencesPatch(microphoneVolume = PreferenceUpdate.Set(77))),
            ClientPreferencesPatch(localization = LocalizationPreferencesPatch(language = PreferenceUpdate.Set("fr"))),
            ClientPreferencesPatch(desktop = DesktopPreferencesPatch(developerMode = PreferenceUpdate.Set(true))),
        )

        val results = patches.map { patch -> async { repository.update(patch) } }.awaitAll()
        assertTrue(results.all { it is OperationResult.Success })
        val saved = assertIs<OperationResult.Success<ClientPreferences>>(repository.get()).value
        assertTrue(saved.appearance.compactMode)
        assertEquals(77, saved.media.microphoneVolume)
        assertEquals("fr", saved.localization.language)
        assertTrue(saved.desktop.developerMode)
        assertEquals(1, store.maximumConcurrentOperations)
    }

    @Test
    fun cancellationFromStorageAlwaysPropagates() = runTest {
        val cancellingRead = object : KeyValueStore {
            override suspend fun read(key: String): String? = throw CancellationException("read cancelled")
            override suspend fun write(key: String, value: String) = Unit
            override suspend fun remove(key: String) = Unit
        }
        assertFailsWith<CancellationException> { ClientPreferencesRepositoryFactory.create(cancellingRead).get() }

        val cancellingWrite = object : KeyValueStore {
            override suspend fun read(key: String): String? = null
            override suspend fun write(key: String, value: String): Unit =
                throw CancellationException("write cancelled")

            override suspend fun remove(key: String) = Unit
        }
        assertFailsWith<CancellationException> {
            ClientPreferencesRepositoryFactory.create(cancellingWrite).replace(ClientPreferences.defaults())
        }
    }

    @Test
    fun resetRemovesTheInstallationDocumentAndReturnsDefaults() = runTest {
        val store = RecordingStore()
        val repository = ClientPreferencesRepositoryFactory.create(store)
        assertIs<OperationResult.Success<ClientPreferences>>(repository.replace(nonDefaultPreferences()))

        val reset = assertIs<OperationResult.Success<ClientPreferences>>(repository.reset()).value
        assertEquals(ClientPreferences.defaults(), reset)
        assertTrue(store.values.isEmpty())
        assertEquals(
            ClientPreferences.defaults(),
            assertIs<OperationResult.Success<ClientPreferences>>(repository.get()).value
        )
    }

    private fun nonDefaultPreferences(): ClientPreferences = ClientPreferences(
        appearance = AppearancePreferences(
            Theme.LIGHT,
            AccentColor("#A1b2C3"),
            compactMode = true,
            reducedMotion = true
        ),
        notifications = NotificationPreferences(
            desktopNotifications = false, notificationSounds = false, directMessageSounds = false,
            serverMessageSounds = false, mentionSounds = false, callSounds = false, mentionsOnly = true,
            channelNotificationModes = mapOf(
                "all" to ChannelNotificationMode.ALL,
                "mention" to ChannelNotificationMode.MENTION,
                "none" to ChannelNotificationMode.NONE,
            ),
            channelMutes = mapOf("forever" to ChannelMute(null), "later" to ChannelMute(4_102_444_800_000)),
            showNotificationContent = false,
        ),
        privacy = PrivacyPreferences(sendTypingIndicators = false, warnExternalLinks = false, displayEmbeds = false),
        localization = LocalizationPreferences("fr-CA", DateFormat.YEAR_FIRST, TimeFormat.TWELVE_HOUR),
        media = MediaPreferences(
            inputDevice = "microphone-id", outputDevice = "speaker-id", videoDevice = "camera-id",
            cameraQuality = MediaQuality.P1080_60, alwaysAskCameraQuality = false, microphoneVolume = 200,
            outputVolume = 199, noiseSuppressionMode = NoiseSuppressionMode.DISABLED,
            echoCancellation = false, automaticGainControl = false,
            screenShareQuality = MediaQuality.P1080_30, screenShareAudio = true,
            alwaysAskScreenShareQuality = false,
        ),
        soundboard = SoundboardPreferences(100, "clip-id"),
        desktop = DesktopPreferences(
            startWithComputer = true, startMinimized = true, minimizeToTray = false,
            spellcheck = false, developerMode = true, hardwareAcceleration = false,
        ),
        keybinds = KeybindPreferences(
            previousChannel = "1", nextChannel = "2", previousServer = "3", nextServer = "4",
            focusComposer = "5", jumpToLatest = "6", markServerRead = "7", toggleSearch = "8",
            togglePins = "9", uploadAttachment = "10", toggleMute = "11", toggleDeafen = "12",
        ),
    )
}

private class RecordingStore(
    private val yieldDuringOperations: Boolean = false,
) : KeyValueStore {
    val values = mutableMapOf<String, String>()
    var writes: Int = 0
    var maximumConcurrentOperations: Int = 0
    private var activeOperations: Int = 0

    override suspend fun read(key: String): String? = operation { values[key] }

    override suspend fun write(key: String, value: String) {
        operation {
            writes++
            values[key] = value
        }
    }

    override suspend fun remove(key: String) {
        operation { values.remove(key) }
    }

    private suspend fun <T> operation(block: () -> T): T {
        activeOperations++
        maximumConcurrentOperations = maxOf(maximumConcurrentOperations, activeOperations)
        return try {
            if (yieldDuringOperations) yield()
            block()
        } finally {
            activeOperations--
        }
    }
}
