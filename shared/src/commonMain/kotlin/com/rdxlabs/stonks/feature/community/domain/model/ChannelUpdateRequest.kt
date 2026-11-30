package com.rdxlabs.stonks.feature.community.domain.model

public data class ChannelUpdateRequest(
    val name: FieldUpdate<String> = FieldUpdate.Unchanged,
    val description: FieldUpdate<String> = FieldUpdate.Unchanged,
    val iconFileId: FieldUpdate<String> = FieldUpdate.Unchanged,
    val nsfw: FieldUpdate<Boolean> = FieldUpdate.Unchanged,
    val slowmodeSeconds: FieldUpdate<Long> = FieldUpdate.Unchanged,
)
