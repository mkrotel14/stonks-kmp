package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class MediaPreferences(
    val inputDevice: String = "default",
    val outputDevice: String = "default",
    val videoDevice: String = "default",
    val cameraQuality: MediaQuality = MediaQuality.P720_30,
    val alwaysAskCameraQuality: Boolean = true,
    val microphoneVolume: Int = 35,
    val outputVolume: Int = 100,
    val noiseSuppressionMode: NoiseSuppressionMode = NoiseSuppressionMode.RNNOISE,
    val echoCancellation: Boolean = true,
    val automaticGainControl: Boolean = true,
    val screenShareQuality: MediaQuality = MediaQuality.P720_30,
    val screenShareAudio: Boolean = false,
    val alwaysAskScreenShareQuality: Boolean = true,
)
