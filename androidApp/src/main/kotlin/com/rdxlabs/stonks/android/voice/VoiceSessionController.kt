package com.rdxlabs.stonks.android.voice

import android.content.Context
import android.content.Intent
import android.util.Log
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.track.RemoteAudioTrack
import io.livekit.android.room.track.screencapture.ScreenCaptureParams
import io.livekit.android.util.flow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

private const val MUSIC_TOPIC = "stonks:music:v2"
private const val TAG = "VoiceSession"

enum class VoiceSessionPhase { IDLE, CONNECTING, CONNECTED, RECONNECTING, FAILED }

data class VoiceSessionState(
    val phase: VoiceSessionPhase = VoiceSessionPhase.IDLE,
    val channelId: String? = null,
    val channelName: String? = null,
    val muted: Boolean = false,
    val deafened: Boolean = false,
    val camera: Boolean = false,
    val screenSharing: Boolean = false,
    val remoteParticipants: Int = 0,
    val failure: String? = null,
)

/**
 * Owns the LiveKit room for the active voice connection. The room outlives
 * navigation inside the home shell, so the call survives while the user keeps
 * chatting — the same contract as the desktop voice dock.
 */
class VoiceSessionController(context: Context) {
    private val appContext = context.applicationContext
    private val room: Room = LiveKit.create(appContext)
    private val sounds = VoiceSoundPlayer(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val remoteAudioTracks = ConcurrentHashMap.newKeySet<RemoteAudioTrack>()
    private var userInitiatedDisconnect = false

    private val mutableState = MutableStateFlow(VoiceSessionState())
    val state: StateFlow<VoiceSessionState> = mutableState.asStateFlow()

    /** LiveKit identities of the participants currently speaking in the room. */
    private val mutableActiveSpeakers = MutableStateFlow<Set<String>>(emptySet())
    val activeSpeakerIds: StateFlow<Set<String>> = mutableActiveSpeakers.asStateFlow()

    /** Latest shared music-queue snapshot from the room's data channel. */
    private val mutableMusic = MutableStateFlow<MusicPlaybackState?>(null)
    val music: StateFlow<MusicPlaybackState?> = mutableMusic.asStateFlow()

    private val musicJson = Json { ignoreUnknownKeys = true }

    init {
        scope.launch {
            room.events.collect { event ->
                runCatching {
                    when (event) {
                        is RoomEvent.Reconnecting ->
                            mutableState.update { it.copy(phase = VoiceSessionPhase.RECONNECTING) }

                        is RoomEvent.Reconnected ->
                            mutableState.update { it.copy(phase = VoiceSessionPhase.CONNECTED) }

                        is RoomEvent.Disconnected -> onDisconnected()

                        is RoomEvent.TrackSubscribed -> {
                            val track = event.track
                            if (track is RemoteAudioTrack) {
                                remoteAudioTracks += track
                                applyDeafen()
                            }
                            refreshRemoteCount()
                        }

                        is RoomEvent.TrackUnsubscribed -> {
                            remoteAudioTracks.remove(event.track)
                            refreshRemoteCount()
                        }

                        is RoomEvent.ParticipantConnected, is RoomEvent.ParticipantDisconnected ->
                            refreshRemoteCount()

                        is RoomEvent.DataReceived -> {
                            if (event.topic == MUSIC_TOPIC) {
                                val snapshot = runCatching {
                                    musicJson.decodeFromString(
                                        MusicPacketDto.serializer(),
                                        event.data.decodeToString(),
                                    )
                                }.onFailure { error ->
                                    Log.w(TAG, "Could not decode a music packet", error)
                                }.getOrNull()?.state
                                if (snapshot != null) {
                                    mutableMusic.value = snapshot.toPlaybackState()
                                }
                            }
                        }

                        else -> Unit
                    }
                }.onFailure { error ->
                    Log.e(TAG, "Unhandled room event failure: $event", error)
                }
            }
        }
        scope.launch {
            room::activeSpeakers.flow
                .sample(500)
                .collect { speakers ->
                    runCatching {
                        mutableActiveSpeakers.value = speakers
                            .mapNotNull { it.identity?.value }
                            .toSet()
                    }.onFailure { error -> Log.w(TAG, "Active speakers update failed", error) }
                }
        }
    }

    suspend fun connect(
        channelId: String,
        channelName: String,
        serverUrl: String,
        token: String,
        microphone: Boolean,
    ) {
        if (mutableState.value.phase != VoiceSessionPhase.IDLE) {
            userInitiatedDisconnect = true
            room.disconnect()
            remoteAudioTracks.clear()
            userInitiatedDisconnect = false
        }
        mutableState.update {
            it.copy(
                phase = VoiceSessionPhase.CONNECTING,
                channelId = channelId,
                channelName = channelName,
                failure = null,
                muted = false,
                deafened = false,
            )
        }
        try {
            room.connect(serverUrl, token)
            room.localParticipant.setMicrophoneEnabled(microphone)
            refreshRemoteCount()
            mutableState.update {
                it.copy(phase = VoiceSessionPhase.CONNECTED, muted = !microphone)
            }
            sounds.play(VoiceSound.CONNECT)
            requestMusicSync()
        } catch (_: Throwable) {
            runCatching { room.disconnect() }
            mutableState.update {
                it.copy(
                    phase = VoiceSessionPhase.FAILED,
                    failure = "Could not connect to the voice server.",
                )
            }
        }
    }

    /** Marks a rejected join attempt before any room connection was made. */
    fun failJoin(channelId: String, channelName: String, message: String) {
        mutableState.update {
            it.copy(
                phase = VoiceSessionPhase.FAILED,
                channelId = channelId,
                channelName = channelName,
                failure = message,
            )
        }
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        if (mutableState.value.screenSharing) {
            scope.launch { runCatching { room.localParticipant.setScreenShareEnabled(false) } }
            ScreenCaptureService.stop(appContext)
        }
        room.disconnect()
        remoteAudioTracks.clear()
        mutableState.value = VoiceSessionState()
        mutableMusic.value = null
        sounds.play(VoiceSound.DISCONNECT)
    }

    fun toggleMute() {
        val target = !mutableState.value.muted
        mutableState.update { it.copy(muted = target) }
        sounds.play(if (target) VoiceSound.MIC_MUTE else VoiceSound.MIC_UNMUTE)
        scope.launch { runCatching { room.localParticipant.setMicrophoneEnabled(!target) } }
    }

    fun toggleDeafen() {
        val target = !mutableState.value.deafened
        mutableState.update { state ->
            state.copy(deafened = target, muted = if (target) true else state.muted)
        }
        sounds.play(if (target) VoiceSound.DEAFEN else VoiceSound.UNDEAFEN)
        if (target) {
            scope.launch { runCatching { room.localParticipant.setMicrophoneEnabled(false) } }
        }
        applyDeafen()
    }

    fun toggleCamera() {
        val target = !mutableState.value.camera
        mutableState.update { it.copy(camera = target) }
        scope.launch { runCatching { room.localParticipant.setCameraEnabled(target) } }
    }

    /** [permissionData] is the granted MediaProjection consent intent; required to start sharing. */
    fun setScreenSharing(enabled: Boolean, permissionData: Intent?) {
        if (enabled && permissionData == null) return
        scope.launch {
            if (enabled) {
                val data = permissionData ?: return@launch
                ScreenCaptureService.start(appContext)
                runCatching {
                    room.localParticipant.setScreenShareEnabled(
                        true,
                        ScreenCaptureParams(mediaProjectionPermissionResultData = data),
                    )
                }
                    .onSuccess { mutableState.update { it.copy(screenSharing = true) } }
                    .onFailure { ScreenCaptureService.stop(appContext) }
            } else {
                runCatching { room.localParticipant.setScreenShareEnabled(false) }
                ScreenCaptureService.stop(appContext)
                mutableState.update { it.copy(screenSharing = false) }
            }
        }
    }

    /** Sends a music control action (pause/resume/skip/stop) to the queue host. */
    fun controlMusic(action: String) {
        val session = mutableMusic.value?.sessionId ?: return
        scope.launch {
            runCatching {
                val payload = musicJson.encodeToString(
                    MusicControlPacket.serializer(),
                    MusicControlPacket(sessionId = session, action = action),
                ).encodeToByteArray()
                room.localParticipant.publishData(payload, topic = MUSIC_TOPIC)
            }
        }
    }

    /** Seeks the current track to [targetSeconds] via the host's seek protocol. */
    fun seekMusic(targetSeconds: Long) {
        val state = mutableMusic.value ?: return
        val itemId = state.currentItemId ?: return
        scope.launch {
            runCatching {
                val payload = musicJson.encodeToString(
                    MusicSeekPacket.serializer(),
                    MusicSeekPacket(
                        sessionId = state.sessionId,
                        itemId = itemId,
                        observedRevision = state.revision,
                        observedPlaybackEpoch = state.playbackEpoch,
                        requestId = "android-${System.nanoTime()}",
                        targetSeconds = targetSeconds,
                    ),
                ).encodeToByteArray()
                room.localParticipant.publishData(payload, topic = MUSIC_TOPIC)
            }
        }
    }

    /**
     * Asks the room for the current music state — the host only rebroadcasts
     * on demand, so a fresh joiner must ask (same as the desktop client).
     */
    fun requestMusicSync() {
        scope.launch {
            runCatching {
                val payload = musicJson.encodeToString(
                    MusicSyncRequestPacket.serializer(),
                    MusicSyncRequestPacket(),
                ).encodeToByteArray()
                room.localParticipant.publishData(payload, topic = MUSIC_TOPIC)
            }
        }
    }

    private fun applyDeafen() {
        val volume = if (mutableState.value.deafened) 0.0 else 1.0
        remoteAudioTracks.forEach { track -> runCatching { track.setVolume(volume) } }
    }

    private fun onDisconnected() {
        if (userInitiatedDisconnect) return
        remoteAudioTracks.clear()
        mutableState.update {
            it.copy(
                phase = VoiceSessionPhase.FAILED,
                failure = "The voice connection was lost.",
            )
        }
    }

    private fun refreshRemoteCount() {
        mutableState.update { it.copy(remoteParticipants = room.remoteParticipants.size) }
    }

    fun release() {
        userInitiatedDisconnect = true
        room.disconnect()
        room.release()
        scope.cancel()
    }
}
