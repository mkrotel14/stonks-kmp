package com.rdxlabs.stonks.android.voice

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Decoded `stonks:music:v2` LiveKit data packet — the shared music queue
 * protocol the desktop client hosts (see src-tauri/src/voice/music in the
 * desktop repo). Only the fields the mobile UI renders are modeled.
 */
@Serializable
internal data class MusicPacketDto(
    val type: String,
    val state: MusicSnapshotDto? = null,
)

@Serializable
internal data class MusicSnapshotDto(
    val sessionId: String = "",
    val revision: Long = 0,
    val active: Boolean = false,
    val currentItemId: String? = null,
    val title: String = "",
    val artist: String? = null,
    val artworkUrl: String? = null,
    val requestedBy: String? = null,
    val paused: Boolean = false,
    val loading: Boolean = false,
    val playbackEpoch: Long = 0,
    val elapsedSeconds: Long = 0,
    val durationSeconds: Long? = null,
)

/** What the Now Playing card renders. */
data class MusicPlaybackState(
    val sessionId: String,
    val revision: Long,
    val active: Boolean,
    val currentItemId: String?,
    val title: String,
    val artist: String?,
    val artworkUrl: String?,
    val paused: Boolean,
    val loading: Boolean,
    val playbackEpoch: Long,
    val elapsedSeconds: Long,
    val durationSeconds: Long?,
)

internal fun MusicSnapshotDto.toPlaybackState() = MusicPlaybackState(
    sessionId = sessionId,
    revision = revision,
    active = active,
    currentItemId = currentItemId,
    title = title,
    artist = artist,
    artworkUrl = artworkUrl,
    paused = paused,
    loading = loading,
    playbackEpoch = playbackEpoch,
    elapsedSeconds = elapsedSeconds,
    durationSeconds = durationSeconds,
)

@Serializable
internal data class MusicControlPacket(
    val type: String = "control",
    val sessionId: String,
    val action: String,
    val itemId: String? = null,
)

@Serializable
internal data class MusicSeekPacket(
    val type: String = "seek",
    val sessionId: String,
    val itemId: String,
    val observedRevision: Long,
    val observedPlaybackEpoch: Long,
    val requestId: String,
    val targetSeconds: Long,
)

@Serializable
internal data class MusicSyncRequestPacket(
    val type: String = "sync_request",
)
