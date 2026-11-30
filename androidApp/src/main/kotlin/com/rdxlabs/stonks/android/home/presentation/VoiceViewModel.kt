package com.rdxlabs.stonks.android.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.android.home.model.UiChannel
import com.rdxlabs.stonks.android.voice.VoiceSessionController
import com.rdxlabs.stonks.android.voice.VoiceSessionPhase
import com.rdxlabs.stonks.android.voice.VoiceSessionState
import com.rdxlabs.stonks.android.voice.MusicPlaybackState
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.voice.domain.repository.VoiceRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Orchestrates voice joins for the home shell: fetches LiveKit credentials
 * from the backend, then hands them to the shared [VoiceSessionController]
 * that owns the room.
 */
class VoiceViewModel(
    private val deployment: Deployment,
    private val voiceRepository: VoiceRepository,
    private val sessionController: VoiceSessionController,
) : ViewModel() {

    val session: StateFlow<VoiceSessionState> = sessionController.state

    val activeSpeakerIds: StateFlow<Set<String>> = sessionController.activeSpeakerIds

    /** Shared music-queue state from the room's data channel. */
    val music: StateFlow<MusicPlaybackState?> = sessionController.music

    fun controlMusic(action: String) = sessionController.controlMusic(action)

    fun seekMusic(targetSeconds: Long) = sessionController.seekMusic(targetSeconds)

    fun connect(channel: UiChannel) {
        val current = session.value
        val active = current.phase == VoiceSessionPhase.CONNECTING ||
            current.phase == VoiceSessionPhase.CONNECTED ||
            current.phase == VoiceSessionPhase.RECONNECTING
        if (active && current.channelId == channel.id) return
        viewModelScope.launch {
            when (val result = voiceRepository.joinChannel(deployment, channel.id)) {
                is OperationResult.Success -> sessionController.connect(
                    channelId = channel.id,
                    channelName = channel.name,
                    serverUrl = result.value.serverUrl,
                    token = result.value.token,
                    microphone = true,
                )

                is OperationResult.Failure -> sessionController.failJoin(
                    channelId = channel.id,
                    channelName = channel.name,
                    message = result.error.message,
                )
            }
        }
    }

    fun disconnect() = sessionController.disconnect()

    fun toggleMute() = sessionController.toggleMute()

    fun toggleDeafen() = sessionController.toggleDeafen()

    fun toggleCamera() = sessionController.toggleCamera()

    fun setScreenSharing(enabled: Boolean, permissionData: android.content.Intent?) =
        sessionController.setScreenSharing(enabled, permissionData)
}
