package com.rdxlabs.stonks.feature.community.domain.model

public data class RoleUpdateRequest(
    val name: FieldUpdate<String> = FieldUpdate.Unchanged,
    val colour: FieldUpdate<String> = FieldUpdate.Unchanged,
    val hoist: FieldUpdate<Boolean> = FieldUpdate.Unchanged,
    val iconFileId: FieldUpdate<String> = FieldUpdate.Unchanged,
)
