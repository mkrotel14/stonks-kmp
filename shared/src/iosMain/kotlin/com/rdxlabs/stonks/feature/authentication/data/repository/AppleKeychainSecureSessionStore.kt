@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.rdxlabs.stonks.feature.authentication.data.repository

import com.rdxlabs.stonks.feature.authentication.domain.model.SessionCredential
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray

import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.set
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Foundation.getBytes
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
        return memScoped {
            val result = alloc<CFTypeRefVar>()
            val status = withQuery(deploymentKey, kSecReturnData to kCFBooleanTrue, kSecMatchLimit to kSecMatchLimitOne) {
                SecItemCopyMatching(it, result.ptr)
            }
            when (status) {
                errSecItemNotFound -> null
                errSecDecode -> removeCorruptItem(deploymentKey)
                errSecSuccess -> {
                    val data = CFBridgingRelease(result.value) as? NSData
                        ?: return@memScoped removeCorruptItem(deploymentKey)
                    val payload = data.toByteArray() ?: return@memScoped removeCorruptItem(deploymentKey)
                    try {
                        decodeCredential(payload) ?: removeCorruptItem(deploymentKey)
                    } finally {
                        payload.fill(0)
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
            withBridged(payload.toNSData()) { data ->
                withQuery(deploymentKey) { query ->
                    withDictionary(kSecValueData to data) { changes ->
                        when (val status = SecItemUpdate(query, changes)) {
                            errSecSuccess -> Unit
                            errSecItemNotFound -> addOrUpdateAfterRace(deploymentKey, data, query, changes)
                            else -> keychainFailure("update", status)
                        }
                    }
                }
            }
        } finally {
            payload.fill(0)
        }
    }

    override suspend fun remove(deploymentKey: String) {
        requireDeploymentKey(deploymentKey)
        when (val status = withQuery(deploymentKey) { SecItemDelete(it) }) {
            errSecSuccess, errSecItemNotFound -> Unit
            else -> keychainFailure("delete", status)
        }
    }

    private fun addOrUpdateAfterRace(
        deploymentKey: String,
        data: CFTypeRef,
        query: CFDictionaryRef,
        changes: CFDictionaryRef,
    ) {
        val status = withQuery(
            deploymentKey,
            kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            kSecValueData to data,
        ) { SecItemAdd(it, null) }
        when (status) {
            errSecSuccess -> Unit
            errSecDuplicateItem -> {
                val retryStatus = SecItemUpdate(query, changes)
                if (retryStatus != errSecSuccess) keychainFailure("update", retryStatus)
            }

            else -> keychainFailure("add", status)
        }
    }

    private fun removeCorruptItem(deploymentKey: String): SessionCredential? {
        when (val status = withQuery(deploymentKey) { SecItemDelete(it) }) {
            errSecSuccess, errSecItemNotFound -> Unit
            else -> keychainFailure("delete corrupt item", status)
        }
        return null
    }

    private inline fun <T> withQuery(
        deploymentKey: String,
        vararg attributes: Pair<CFTypeRef?, CFTypeRef?>,
        block: (CFDictionaryRef) -> T,
    ): T = withBridged(serviceName) { service ->
        withBridged(deploymentKey) { account ->
            withDictionary(
                kSecClass to kSecClassGenericPassword,
                kSecAttrService to service,
                kSecAttrAccount to account,
                *attributes,
                block = block,
            )
        }
    }

    private inline fun <T> withBridged(value: Any, block: (CFTypeRef) -> T): T {
        val pointer = checkNotNull(CFBridgingRetain(value))
        return try {
            block(pointer)
        } finally {
            CFRelease(pointer)
        }
    }

    // Security expects CFString keys and CF values, not boxed Kotlin C pointers in an NSDictionary.
    private inline fun <T> withDictionary(
        vararg entries: Pair<CFTypeRef?, CFTypeRef?>,
        block: (CFDictionaryRef) -> T,
    ): T = memScoped {
        val keys = allocArray<COpaquePointerVar>(entries.size)
        val values = allocArray<COpaquePointerVar>(entries.size)
        entries.forEachIndexed { index, (key, value) ->
            keys[index] = checkNotNull(key)
            values[index] = checkNotNull(value)
        }
        val dictionary = checkNotNull(
            CFDictionaryCreate(
                null, keys, values, entries.size.toLong(),
                kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr,
            ),
        )
        try {
            block(dictionary)
        } finally {
            CFRelease(dictionary)
        }
    }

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

    @OptIn(BetaInteropApi::class)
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


    private companion object {
        private val MAGIC: ByteArray = byteArrayOf(0x53, 0x54, 0x4e, 0x4b)
        private const val FORMAT_VERSION: Byte = 1
        private const val HEADER_BYTES: Int = 13
        private const val MAX_FIELD_BYTES: Int = 1024 * 1024
        private const val MAX_PAYLOAD_BYTES: Int = HEADER_BYTES + (MAX_FIELD_BYTES * 2)
    }
}
