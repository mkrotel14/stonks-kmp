package com.rdxlabs.stonks.feature.settings.profile.domain.model

public interface ProfileImageSource {
    public val fileName: String
    public val contentType: String
    public val size: Long

    /** Returns -1 at end of input and never retains [destination]. */
    public suspend fun read(destination: ByteArray, offset: Int, length: Int): Int

    /** Called exactly once by a save attempt, including failed or cancelled reads. */
    public suspend fun close()
}
