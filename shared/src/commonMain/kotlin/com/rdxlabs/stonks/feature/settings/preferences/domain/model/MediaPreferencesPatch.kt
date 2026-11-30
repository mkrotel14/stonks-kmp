package com.rdxlabs.stonks.feature.settings.preferences.domain.model

public data class MediaPreferencesPatch(
    val inputDevice: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val outputDevice: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val videoDevice: PreferenceUpdate<String> = PreferenceUpdate.Keep,
    val cameraQuality: PreferenceUpdate<MediaQuality> = PreferenceUpdate.Keep,
    val alwaysAskCameraQuality: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val microphoneVolume: PreferenceUpdate<Int> = PreferenceUpdate.Keep,
    val outputVolume: PreferenceUpdate<Int> = PreferenceUpdate.Keep,
    val noiseSuppressionMode: PreferenceUpdate<NoiseSuppressionMode> = PreferenceUpdate.Keep,
    val echoCancellation: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val automaticGainControl: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val screenShareQuality: PreferenceUpdate<MediaQuality> = PreferenceUpdate.Keep,
    val screenShareAudio: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
    val alwaysAskScreenShareQuality: PreferenceUpdate<Boolean> = PreferenceUpdate.Keep,
) {
    public fun applyTo(value: MediaPreferences): MediaPreferences = value.copy(
        inputDevice = inputDevice.resolve(value.inputDevice),
        outputDevice = outputDevice.resolve(value.outputDevice),
        videoDevice = videoDevice.resolve(value.videoDevice),
        cameraQuality = cameraQuality.resolve(value.cameraQuality),
        alwaysAskCameraQuality = alwaysAskCameraQuality.resolve(value.alwaysAskCameraQuality),
        microphoneVolume = microphoneVolume.resolve(value.microphoneVolume),
        outputVolume = outputVolume.resolve(value.outputVolume),
        noiseSuppressionMode = noiseSuppressionMode.resolve(value.noiseSuppressionMode),
        echoCancellation = echoCancellation.resolve(value.echoCancellation),
        automaticGainControl = automaticGainControl.resolve(value.automaticGainControl),
        screenShareQuality = screenShareQuality.resolve(value.screenShareQuality),
        screenShareAudio = screenShareAudio.resolve(value.screenShareAudio),
        alwaysAskScreenShareQuality = alwaysAskScreenShareQuality.resolve(value.alwaysAskScreenShareQuality),
    )
}
