package com.rdxlabs.stonks.feature.authentication.data.storage

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import java.io.IOException
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal class AndroidKeystoreSecureSessionStore(
    private val preferences: SharedPreferences,
    private val ioDispatcher: CoroutineDispatcher,
) : SecureSessionStore {
    override suspend fun read(deploymentKey: String): SessionCredential? = withContext(ioDispatcher) {
        synchronized(lock) {
            val storageKey = storageKey(deploymentKey)
            val storedValue = preferences.all[storageKey] ?: return@synchronized null
            if (storedValue !is String) {
                removeStoredValue(storageKey)
                return@synchronized null
            }

            try {
                decrypt(deploymentKey, storedValue)
            } catch (_: IllegalArgumentException) {
                removeStoredValue(storageKey)
                null
            } catch (_: GeneralSecurityException) {
                removeStoredValue(storageKey)
                null
            } catch (_: IOException) {
                removeStoredValue(storageKey)
                null
            }
        }
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential): Unit =
        withContext(ioDispatcher) {
            synchronized(lock) {
                val encryptedCredential = encrypt(deploymentKey, credential)
                if (!preferences.edit().putString(storageKey(deploymentKey), encryptedCredential).commit()) {
                    throw IOException("Could not persist the encrypted session credential.")
                }
            }
        }

    override suspend fun remove(deploymentKey: String): Unit = withContext(ioDispatcher) {
        synchronized(lock) {
            removeStoredValue(storageKey(deploymentKey))
        }
    }

    private fun encrypt(deploymentKey: String, credential: SessionCredential): String {
        val plaintext = encodeCredential(credential)
        val aad = associatedData(deploymentKey)
        try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            cipher.updateAAD(aad)
            val ciphertext = cipher.doFinal(plaintext)
            val envelope = ByteBuffer.allocate(1 + GCM_IV_BYTES + ciphertext.size)
                .put(ENVELOPE_VERSION)
                .put(cipher.iv)
                .put(ciphertext)
                .array()
            return Base64.encodeToString(envelope, Base64.NO_WRAP)
        } finally {
            plaintext.fill(0)
            aad.fill(0)
        }
    }

    private fun decrypt(deploymentKey: String, encodedEnvelope: String): SessionCredential {
        if (encodedEnvelope.length > MAX_ENCODED_ENVELOPE_LENGTH) {
            throw IOException("Encrypted session credential is too large.")
        }

        val envelope = Base64.decode(encodedEnvelope, Base64.DEFAULT)
        if (envelope.size < 1 + GCM_IV_BYTES + GCM_TAG_BYTES || envelope[0] != ENVELOPE_VERSION) {
            throw IOException("Encrypted session credential has an invalid envelope.")
        }

        val iv = envelope.copyOfRange(1, 1 + GCM_IV_BYTES)
        val ciphertext = envelope.copyOfRange(1 + GCM_IV_BYTES, envelope.size)
        val aad = associatedData(deploymentKey)
        val plaintext = try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)
            cipher.doFinal(ciphertext)
        } finally {
            envelope.fill(0)
            ciphertext.fill(0)
            aad.fill(0)
        }

        return try {
            decodeCredential(plaintext)
        } finally {
            plaintext.fill(0)
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(AES_KEY_BITS)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return keyGenerator.generateKey()
    }

    private fun removeStoredValue(storageKey: String) {
        if (preferences.contains(storageKey) && !preferences.edit().remove(storageKey).commit()) {
            throw IOException("Could not remove the encrypted session credential.")
        }
    }

    private fun storageKey(deploymentKey: String): String {
        val input = deploymentKey.toByteArray(Charsets.UTF_8)
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(input)
            STORAGE_KEY_PREFIX + Base64.encodeToString(
                digest,
                Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE,
            )
        } finally {
            input.fill(0)
        }
    }

    private fun associatedData(deploymentKey: String): ByteArray =
        "$AAD_PREFIX$deploymentKey".toByteArray(Charsets.UTF_8)

    private fun encodeCredential(credential: SessionCredential): ByteArray {
        val token = credential.token.toByteArray(Charsets.UTF_8)
        val sessionId = credential.sessionId.toByteArray(Charsets.UTF_8)
        try {
            require(token.size <= MAX_FIELD_BYTES && sessionId.size <= MAX_FIELD_BYTES) {
                "Session credential exceeds the supported size."
            }
            return ByteBuffer.allocate(1 + Int.SIZE_BYTES + token.size + Int.SIZE_BYTES + sessionId.size)
                .put(PAYLOAD_VERSION)
                .putInt(token.size)
                .put(token)
                .putInt(sessionId.size)
                .put(sessionId)
                .array()
        } finally {
            token.fill(0)
            sessionId.fill(0)
        }
    }

    private fun decodeCredential(payload: ByteArray): SessionCredential {
        val buffer = ByteBuffer.wrap(payload)
        if (buffer.remaining() < 1 || buffer.get() != PAYLOAD_VERSION) {
            throw IOException("Session credential has an unsupported payload version.")
        }
        val token = readField(buffer)
        val sessionId = readField(buffer)
        if (buffer.hasRemaining()) {
            throw IOException("Session credential contains trailing data.")
        }

        return try {
            SessionCredential(
                token = token.toString(Charsets.UTF_8),
                sessionId = sessionId.toString(Charsets.UTF_8),
            )
        } finally {
            token.fill(0)
            sessionId.fill(0)
        }
    }

    private fun readField(buffer: ByteBuffer): ByteArray {
        if (buffer.remaining() < Int.SIZE_BYTES) {
            throw IOException("Session credential is truncated.")
        }
        val size = buffer.int
        if (size < 0 || size > MAX_FIELD_BYTES || size > buffer.remaining()) {
            throw IOException("Session credential contains an invalid field length.")
        }
        return ByteArray(size).also(buffer::get)
    }

    private companion object {
        val lock = Any()

        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "com.rdxlabs.stonks.auth.session.aes.v1"
        const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        const val AES_KEY_BITS = 256
        const val GCM_TAG_BITS = 128
        const val GCM_TAG_BYTES = GCM_TAG_BITS / Byte.SIZE_BITS
        const val GCM_IV_BYTES = 12
        const val MAX_FIELD_BYTES = 1024 * 1024
        const val MAX_ENCODED_ENVELOPE_LENGTH = 3 * 1024 * 1024
        const val STORAGE_KEY_PREFIX = "credential."
        const val AAD_PREFIX = "stonks.session.v1\u0000"
        const val ENVELOPE_VERSION: Byte = 1
        const val PAYLOAD_VERSION: Byte = 1
    }
}
