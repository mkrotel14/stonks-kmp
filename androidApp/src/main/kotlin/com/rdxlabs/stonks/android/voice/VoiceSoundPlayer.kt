package com.rdxlabs.stonks.android.voice

import android.content.Context
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.rdxlabs.stonks.android.R

/** Plays the bundled voice cue clips — the same assets the desktop client uses. */
class VoiceSoundPlayer(private val context: Context) {
    fun play(sound: VoiceSound) {
        runCatching {
            MediaPlayer.create(context, sound.res)?.apply {
                setOnCompletionListener { player -> player.release() }
                start()
            }
        }
    }
}

enum class VoiceSound(@RawRes val res: Int) {
    CONNECT(R.raw.voice_connect),
    DISCONNECT(R.raw.voice_disconnect),
    MIC_MUTE(R.raw.microphone_mute),
    MIC_UNMUTE(R.raw.microphone_unmute),
    DEAFEN(R.raw.headphones_deafen),
    UNDEAFEN(R.raw.headphones_undeafen),
}
