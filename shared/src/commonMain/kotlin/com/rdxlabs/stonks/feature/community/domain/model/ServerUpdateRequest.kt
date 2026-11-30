package com.rdxlabs.stonks.feature.community.domain.model

public data class ServerUpdateRequest(
    val name: FieldUpdate<String> = FieldUpdate.Unchanged,
    val description: FieldUpdate<String> = FieldUpdate.Unchanged,
    val iconFileId: FieldUpdate<String> = FieldUpdate.Unchanged,
    val bannerFileId: FieldUpdate<String> = FieldUpdate.Unchanged,
    val ownerId: FieldUpdate<String> = FieldUpdate.Unchanged,
    val discoverable: FieldUpdate<Boolean> = FieldUpdate.Unchanged,
    val analyticsEnabled: FieldUpdate<Boolean> = FieldUpdate.Unchanged,
)
