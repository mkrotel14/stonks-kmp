package com.rdxlabs.stonks.feature.community.domain.model

public data class MemberEditRequest(
    val nickname: FieldUpdate<String> = FieldUpdate.Unchanged,
    val pronouns: FieldUpdate<String> = FieldUpdate.Unchanged,
    val avatarFileId: FieldUpdate<String> = FieldUpdate.Unchanged,
    val roleIds: FieldUpdate<List<String>> = FieldUpdate.Unchanged,
    val timeoutUntil: FieldUpdate<String> = FieldUpdate.Unchanged,
    val canPublish: FieldUpdate<Boolean> = FieldUpdate.Unchanged,
    val canReceive: FieldUpdate<Boolean> = FieldUpdate.Unchanged,
    val voiceChannelId: FieldUpdate<String> = FieldUpdate.Unchanged,
)
