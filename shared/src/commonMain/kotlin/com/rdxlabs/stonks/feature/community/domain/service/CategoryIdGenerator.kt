package com.rdxlabs.stonks.feature.community.domain.service

public fun interface CategoryIdGenerator {
    public fun generate(existingIds: Set<String>): String
}
