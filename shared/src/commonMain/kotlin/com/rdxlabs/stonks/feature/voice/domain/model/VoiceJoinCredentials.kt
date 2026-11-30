package com.rdxlabs.stonks.feature.voice.domain.model

/** Credentials that let a client connect a LiveKit room for one voice channel. */
public data class VoiceJoinCredentials(
    val channelId: String,
    val token: String,
    val serverUrl: String,
)
