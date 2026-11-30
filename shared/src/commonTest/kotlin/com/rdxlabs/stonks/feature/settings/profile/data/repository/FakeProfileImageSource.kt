package com.rdxlabs.stonks.feature.settings.profile.data.repository

import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileImageSource

internal class FakeProfileImageSource(
    override val size: Long,
    private val chunks: MutableList<ByteArray>,
    override val fileName: String = "image.png",
    override val contentType: String = "image/png",
    private val readFailure: Throwable? = null,
    private val closeFailure: Throwable? = null,
) : ProfileImageSource {
    var closeCount: Int = 0
    val requestedLengths: MutableList<Int> = mutableListOf()

    override suspend fun read(destination: ByteArray, offset: Int, length: Int): Int {
        readFailure?.let { throw it }
        requestedLengths += length
        if (chunks.isEmpty()) return -1
        val chunk = chunks.removeAt(0)
        if (chunk.isEmpty()) return 0
        require(chunk.size <= length)
        chunk.copyInto(destination, offset)
        return chunk.size
    }

    override suspend fun close() {
        closeCount++
        closeFailure?.let { throw it }
    }

    companion object {
        fun bytes(value: String): FakeProfileImageSource {
            val bytes = value.encodeToByteArray()
            return FakeProfileImageSource(bytes.size.toLong(), mutableListOf(bytes))
        }
    }
}
