@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rdxlabs.stonks.feature.messaging.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
internal data class MessageUserReferenceDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val username: String,
    val discriminator: String,
    @SerialName("display_name") @JsonNames("displayName") val displayName: String? = null,
    val pronouns: String? = null,
    val avatar: MessageFileDto? = null,
    val relations: List<MessageRelationshipDto> = emptyList(),
    val badges: Long = 0,
    val status: MessageUserStatusDto? = null,
    val flags: Long = 0,
    val privileged: Boolean = false,
    val bot: MessageBotReferenceDto? = null,
    val relationship: String,
    val online: Boolean,
)

@Serializable
internal data class MessageRelationshipDto(
    @SerialName("_id") @JsonNames("id", "user_id", "userId") val userId: String,
    val status: String,
)

@Serializable
internal data class MessageUserStatusDto(
    val text: String? = null,
    val presence: String? = null,
)

@Serializable
internal data class MessageBotReferenceDto(
    @SerialName("owner") @JsonNames("owner_id", "ownerId") val ownerId: String,
)

@Serializable
internal data class MessageMemberReferenceDto(
    @SerialName("_id") @JsonNames("id") val id: MessageMemberIdDto,
    @SerialName("joined_at") @JsonNames("joinedAt") val joinedAt: String,
    val nickname: String? = null,
    val pronouns: String? = null,
    val avatar: MessageFileDto? = null,
    val roles: List<String> = emptyList(),
    val timeout: String? = null,
    @SerialName("can_publish") @JsonNames("canPublish") val canPublish: Boolean = true,
    @SerialName("can_receive") @JsonNames("canReceive") val canReceive: Boolean = true,
)

@Serializable
internal data class MessageMemberIdDto(
    val server: String,
    val user: String,
)

@Serializable
internal data class MessageRoleReferenceDto(
    @SerialName("_id") @JsonNames("id") val id: String,
    val name: String,
    val permissions: MessagePermissionOverrideDto,
    @JsonNames("color") val colour: String? = null,
    val hoist: Boolean = false,
    val rank: Long = 0,
    val icon: MessageFileDto? = null,
    val owner: String? = null,
)

@Serializable
internal data class MessagePermissionOverrideDto(
    @JsonNames("allow") val a: Long = 0,
    @JsonNames("deny") val d: Long = 0,
)
