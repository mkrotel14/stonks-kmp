package com.rdxlabs.stonks.feature.settings.profile.domain.model

public fun interface ProfileUploadProgress {
    public fun onProgress(kind: ProfileImageKind, bytesRead: Long, totalBytes: Long)

    public companion object {
        public val None: ProfileUploadProgress = ProfileUploadProgress { _, _, _ -> }
    }
}
