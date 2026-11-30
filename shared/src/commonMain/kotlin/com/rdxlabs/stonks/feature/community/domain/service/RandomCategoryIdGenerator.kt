package com.rdxlabs.stonks.feature.community.domain.service

import kotlin.random.Random

public object RandomCategoryIdGenerator : CategoryIdGenerator {
    override fun generate(existingIds: Set<String>): String {
        var candidate: String
        do {
            candidate = buildString(ID_LENGTH) {
                repeat(ID_LENGTH) { append(ALPHABET[Random.Default.nextInt(ALPHABET.length)]) }
            }
        } while (candidate in existingIds)
        return candidate
    }

    private const val ID_LENGTH: Int = 16
    private const val ALPHABET: String = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
}
