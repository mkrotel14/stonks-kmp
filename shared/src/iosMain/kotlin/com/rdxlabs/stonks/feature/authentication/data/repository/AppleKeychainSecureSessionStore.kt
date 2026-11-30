@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import kotlinx.cinterop.CFTypeRefVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecDecode
import platform.Security.errSecDuplicateItem
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

public class AppleKeychainSecureSessionStore(
    private val serviceName: String,
) : SecureSessionStore {
    init {
        require(serviceName.isNotBlank()) { "Keychain service name must not be blank." }
    }

    override suspend fun read(deploymentKey: String): SessionCredential? {
        requireDeploymentKey(deploymentKey)
        val query = baseQuery(deploymentKey) + mapOf(
            kSecReturnData to true,
            kSecMatchLimit to kSecMatchLimitOne,
        )

        return memScoped {
            val result = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(query.asDictionary(), result.ptr)
            when (status) {
                errSecItemNotFound -> null
                errSecDecode -> removeCorruptItem(deploymentKey)
                errSecSuccess -> {
                    val value = result.value
                    try {
                        val data = value as? NSData ?: return@memScoped removeCorruptItem(deploymentKey)
                        val payload = data.toByteArray()
                            ?: return@memScoped removeCorruptItem(deploymentKey)
                        try {
                            decodeCredential(payload) ?: removeCorruptItem(deploymentKey)
                        } finally {
                            payload.fill(0)
                        }
                    } finally {
                        if (value != null) CFRelease(value)
                    }
                }

                else -> keychainFailure("read", status)
            }
        }
    }

    override suspend fun write(deploymentKey: String, credential: SessionCredential) {
        requireDeploymentKey(deploymentKey)
        val payload = encodeCredential(credential)
        try {
            val data = payload.toNSData()
            val query = baseQuery(deploymentKey)
            val updateStatus = SecItemUpdate(
                query.asDictionary(),
                mapOf<Any?, Any?>(kSecValueData to data).asDictionary(),
            )
            when (updateStatus) {
                errSecSuccess -> Unit
                errSecItemNotFound -> addOrUpdateAfterRace(deploymentKey, data)
                else -> keychainFailure("update", updateStatus)
            }
        } finally {
            payload.fill(0)
        }
    }

    override suspend fun remove(deploymentKey: String) {
        requireDeploymentKey(deploymentKey)
        when (val status = SecItemDelete(baseQuery(deploymentKey).asDictionary())) {
            errSecSuccess, errSecItemNotFound -> Unit
            else -> keychainFailure("delete", status)
        }
    }

    private fun addOrUpdateAfterRace(deploymentKey: String, data: NSData) {
        val attributes = baseQuery(deploymentKey) + mapOf(
            kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            kSecValueData to data,
        )
        when (val addStatus = SecItemAdd(attributes.asDictionary(), null)) {
            errSecSuccess -> Unit
            errSecDuplicateItem -> {
                val retryStatus = SecItemUpdate(
                    baseQuery(deploymentKey).asDictionary(),
                    mapOf<Any?, Any?>(kSecValueData to data).asDictionary(),
                )
                if (retryStatus != errSecSuccess) keychainFailure("update", retryStatus)
            }

            else -> keychainFailure("add", addStatus)
        }
    }

    private fun removeCorruptItem(deploymentKey: String): SessionCredential? {
        when (val status = SecItemDelete(baseQuery(deploymentKey).asDictionary())) {
            errSecSuccess, errSecItemNotFound -> Unit
            else -> keychainFailure("delete corrupt item", status)
        }
        return null
    }

    private fun baseQuery(deploymentKey: String): Map<Any?, Any?> = mapOf(
        kSecClass to kSecClassGenericPassword,
        kSecAttrService to serviceName,
        kSecAttrAccount to deploymentKey,
    )

    private fun requireDeploymentKey(deploymentKey: String) {
        require(deploymentKey.isNotBlank()) { "Deployment key must not be blank." }
    }

    private fun keychainFailure(operation: String, status: Int): Nothing =
        error("Apple Keychain $operation failed with OSStatus $status.")

    private fun encodeCredential(credential: SessionCredential): ByteArray {
        val token = credential.token.encodeToByteArray()
        val sessionId = credential.sessionId.encodeToByteArray()
        try {
            require(token.size <= MAX_FIELD_BYTES && sessionId.size <= MAX_FIELD_BYTES) {
                "Session credential exceeds the supported Keychain payload size."
            }

            return ByteArray(HEADER_BYTES + token.size + sessionId.size).also { payload ->
                MAGIC.copyInto(payload)
                payload[MAGIC.size] = FORMAT_VERSION
                payload.writeInt(MAGIC.size + 1, token.size)
                payload.writeInt(MAGIC.size + 5, sessionId.size)
                token.copyInto(payload, HEADER_BYTES)
                sessionId.copyInto(payload, HEADER_BYTES + token.size)
            }
        } finally {
            token.fill(0)
            sessionId.fill(0)
        }
    }

    private fun decodeCredential(payload: ByteArray): SessionCredential? {
        if (payload.size < HEADER_BYTES || !payload.startsWith(MAGIC)) return null
        if (payload[MAGIC.size] != FORMAT_VERSION) return null

        val tokenSize = payload.readInt(MAGIC.size + 1)
        val sessionIdSize = payload.readInt(MAGIC.size + 5)
        if (tokenSize < 0 || sessionIdSize < 0) return null
        if (tokenSize > MAX_FIELD_BYTES || sessionIdSize > MAX_FIELD_BYTES) return null
        if (HEADER_BYTES.toLong() + tokenSize + sessionIdSize != payload.size.toLong()) return null

        val tokenBytes = payload.copyOfRange(HEADER_BYTES, HEADER_BYTES + tokenSize)
        val sessionBytes = payload.copyOfRange(HEADER_BYTES + tokenSize, payload.size)
        return try {
            SessionCredential(
                token = tokenBytes.decodeToString(throwOnInvalidSequence = true),
                sessionId = sessionBytes.decodeToString(throwOnInvalidSequence = true),
            )
        } catch (_: CharacterCodingException) {
            null
        } finally {
            tokenBytes.fill(0)
            sessionBytes.fill(0)
        }
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private fun ByteArray.writeInt(offset: Int, value: Int) {
        this[offset] = (value ushr 24).toByte()
        this[offset + 1] = (value ushr 16).toByte()
        this[offset + 2] = (value ushr 8).toByte()
        this[offset + 3] = value.toByte()
    }

    private fun ByteArray.readInt(offset: Int): Int =
        (this[offset].toInt() and 0xff shl 24) or
                (this[offset + 1].toInt() and 0xff shl 16) or
                (this[offset + 2].toInt() and 0xff shl 8) or
                (this[offset + 3].toInt() and 0xff)

    private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }

    private fun NSData.toByteArray(): ByteArray? {
        if (length > MAX_PAYLOAD_BYTES.toULong()) return null
        return ByteArray(length.toInt()).also { bytes ->
            if (bytes.isNotEmpty()) {
                bytes.usePinned { pinned -> getBytes(pinned.addressOf(0), length) }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<Any?, Any?>.asDictionary(): CFDictionaryRef = this as CFDictionaryRef

    private companion object {
        private val MAGIC: ByteArray = byteArrayOf(0x53, 0x54, 0x4e, 0x4b)
        private const val FORMAT_VERSION: Byte = 1
        private const val HEADER_BYTES: Int = 13
        private const val MAX_FIELD_BYTES: Int = 1024 * 1024
        private const val MAX_PAYLOAD_BYTES: Int = HEADER_BYTES + (MAX_FIELD_BYTES * 2)
    }
}
