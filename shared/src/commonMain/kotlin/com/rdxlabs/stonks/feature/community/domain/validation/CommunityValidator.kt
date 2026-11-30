package com.rdxlabs.stonks.feature.community.domain.validation

import com.rdxlabs.stonks.feature.community.domain.model.BanMemberRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.CategoryReplacementRequest
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ServerUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.gateway.domain.model.Category

public object CommunityValidator {
    public fun validateId(value: String, field: String = "id"): List<CommunityValidationIssue> =
        if (value.length in ID_MIN_LENGTH..ID_MAX_LENGTH && value.all { it.isAsciiLetterOrDigit() }) {
            emptyList()
        } else {
            listOf(issue(field, "must contain 1 to 64 ASCII alphanumeric characters"))
        }

    public fun validateInviteCode(code: String): List<CommunityValidationIssue> =
        if (code.length in INVITE_MIN_LENGTH..INVITE_MAX_LENGTH &&
            code.all { it.isAsciiLetterOrDigit() || it == '_' || it == '-' }
        ) {
            emptyList()
        } else {
            listOf(issue("code", "must contain 1 to 64 ASCII letters, digits, underscores, or hyphens"))
        }

    public fun validate(request: ServerUpdateRequest): List<CommunityValidationIssue> = buildList {
        if (listOf(
                request.name,
                request.description,
                request.iconFileId,
                request.bannerFileId,
                request.ownerId,
                request.discoverable,
                request.analyticsEnabled,
            ).all { it === FieldUpdate.Unchanged }
        ) {
            add(issue("request", "must contain at least one server change"))
        }
        validateRequiredNameUpdate(request.name, "name")
        validateOptionalDescriptionUpdate(request.description, "description")
        validateFileUpdate(request.iconFileId, "iconFileId")
        validateFileUpdate(request.bannerFileId, "bannerFileId")
        validateRequiredIdUpdate(request.ownerId, "ownerId")
        rejectClear(request.discoverable, "discoverable")
        rejectClear(request.analyticsEnabled, "analyticsEnabled")
    }

    public fun validate(request: ChannelCreateRequest): List<CommunityValidationIssue> = buildList {
        validateName(request.name, "name")
        request.description?.let { validateDescription(it, "description") }
    }

    public fun validate(request: ChannelUpdateRequest): List<CommunityValidationIssue> = buildList {
        validateRequiredNameUpdate(request.name, "name")
        validateOptionalDescriptionUpdate(request.description, "description")
        validateFileUpdate(request.iconFileId, "iconFileId")
        rejectClear(request.nsfw, "nsfw")
        when (val slowmode = request.slowmodeSeconds) {
            is FieldUpdate.Set -> if (slowmode.value !in SLOWMODE_MIN..SLOWMODE_MAX) {
                add(issue("slowmodeSeconds", "must be between 0 and 21600"))
            }

            else -> Unit
        }
    }

    public fun validate(request: RoleCreateRequest): List<CommunityValidationIssue> = buildList {
        validateName(request.name, "name")
    }

    public fun validate(request: RoleUpdateRequest): List<CommunityValidationIssue> = buildList {
        validateRequiredNameUpdate(request.name, "name")
        when (val colour = request.colour) {
            is FieldUpdate.Set -> if (colour.value.isBlank() || colour.value.length > COLOUR_MAX_LENGTH) {
                add(issue("colour", "must contain 1 to 128 characters"))
            }

            else -> Unit
        }
        rejectClear(request.hoist, "hoist")
        validateFileUpdate(request.iconFileId, "iconFileId")
    }

    public fun validate(request: SetRolePermissionsRequest): List<CommunityValidationIssue> =
        validateId(request.roleId, "roleId")

    public fun validate(request: MemberEditRequest): List<CommunityValidationIssue> = buildList {
        if (listOf(
                request.nickname,
                request.pronouns,
                request.avatarFileId,
                request.roleIds,
                request.timeoutUntil,
                request.canPublish,
                request.canReceive,
                request.voiceChannelId,
            ).all { it === FieldUpdate.Unchanged }
        ) {
            add(issue("request", "must contain at least one member change"))
        }
        validateOptionalNameUpdate(request.nickname, "nickname")
        when (val pronouns = request.pronouns) {
            is FieldUpdate.Set -> validateTrimmedText(pronouns.value, "pronouns", PRONOUNS_MAX_LENGTH)
            else -> Unit
        }
        validateFileUpdate(request.avatarFileId, "avatarFileId")
        when (val roles = request.roleIds) {
            is FieldUpdate.Set -> {
                roles.value.forEachIndexed { index, id -> addAll(validateId(id, "roleIds[$index]")) }
                if (roles.value.distinct().size != roles.value.size) {
                    add(issue("roleIds", "must not contain duplicate role IDs"))
                }
            }

            else -> Unit
        }
        when (val timeout = request.timeoutUntil) {
            is FieldUpdate.Set -> if (timeout.value.isBlank()) add(issue("timeoutUntil", "must not be blank"))
            else -> Unit
        }
        when (val channel = request.voiceChannelId) {
            is FieldUpdate.Set -> addAll(validateId(channel.value, "voiceChannelId"))
            else -> Unit
        }
    }

    public fun validate(request: BanMemberRequest): List<CommunityValidationIssue> = buildList {
        request.reason?.let { validateDescription(it, "reason") }
        request.deleteMessageSeconds?.let {
            if (it !in DELETE_MESSAGES_MIN..DELETE_MESSAGES_MAX) {
                add(issue("deleteMessageSeconds", "must be between 0 and 604800"))
            }
        }
    }

    public fun validate(request: CreateInviteRequest): List<CommunityValidationIssue> = buildList {
        request.maximumUses?.let {
            if (it !in INVITE_USES_MIN..INVITE_USES_MAX) {
                add(issue("maximumUses", "must be between 1 and 100"))
            }
        }
        request.expiresAt?.let {
            if (it.isBlank()) add(issue("expiresAt", "must not be blank"))
        }
    }

    public fun validate(request: CategoryReplacementRequest): List<CommunityValidationIssue> =
        validateCategories(request.categories)

    public fun validateCategories(categories: List<Category>): List<CommunityValidationIssue> = buildList {
        categories.forEachIndexed { categoryIndex, category ->
            addAll(validateId(category.id, "categories[$categoryIndex].id"))
            validateName(category.title, "categories[$categoryIndex].title")
            category.channelIds.forEachIndexed { channelIndex, channelId ->
                addAll(validateId(channelId, "categories[$categoryIndex].channelIds[$channelIndex]"))
            }
        }
        if (categories.map(Category::id).distinct().size != categories.size) {
            add(issue("categories", "must not contain duplicate category IDs"))
        }
        val channelIds = categories.flatMap(Category::channelIds)
        if (channelIds.distinct().size != channelIds.size) {
            add(issue("categories", "a channel may belong to at most one category"))
        }
    }

    private fun MutableList<CommunityValidationIssue>.validateRequiredNameUpdate(
        update: FieldUpdate<String>,
        field: String,
    ): Unit = when (update) {
        is FieldUpdate.Set -> validateName(update.value, field)
        FieldUpdate.Clear -> {
            add(issue(field, "cannot be cleared"))
            Unit
        }

        FieldUpdate.Unchanged -> Unit
    }

    private fun MutableList<CommunityValidationIssue>.validateOptionalNameUpdate(
        update: FieldUpdate<String>,
        field: String,
    ): Unit = when (update) {
        is FieldUpdate.Set -> validateName(update.value, field)
        else -> Unit
    }

    private fun MutableList<CommunityValidationIssue>.validateOptionalDescriptionUpdate(
        update: FieldUpdate<String>,
        field: String,
    ): Unit = when (update) {
        is FieldUpdate.Set -> validateDescription(update.value, field)
        else -> Unit
    }

    private fun MutableList<CommunityValidationIssue>.validateRequiredIdUpdate(
        update: FieldUpdate<String>,
        field: String,
    ): Unit = when (update) {
        is FieldUpdate.Set -> {
            addAll(validateId(update.value, field))
            Unit
        }

        FieldUpdate.Clear -> {
            add(issue(field, "cannot be cleared"))
            Unit
        }

        FieldUpdate.Unchanged -> Unit
    }

    private fun MutableList<CommunityValidationIssue>.validateFileUpdate(
        update: FieldUpdate<String>,
        field: String,
    ): Unit {
        if (update is FieldUpdate.Set &&
            (update.value.length !in FILE_ID_MIN_LENGTH..FILE_ID_MAX_LENGTH ||
                    !update.value.all { it.isAsciiLetterOrDigit() })
        ) {
            add(issue(field, "must contain 1 to 128 ASCII alphanumeric characters"))
        }
    }

    private fun MutableList<CommunityValidationIssue>.rejectClear(update: FieldUpdate<*>, field: String) {
        if (update === FieldUpdate.Clear) add(issue(field, "cannot be cleared"))
    }

    private fun MutableList<CommunityValidationIssue>.validateName(value: String, field: String) {
        validateTrimmedText(value, field, NAME_MAX_LENGTH)
    }

    private fun MutableList<CommunityValidationIssue>.validateTrimmedText(
        value: String,
        field: String,
        maximumLength: Int,
    ) {
        if (value.length !in 1..maximumLength || value != value.trim()) {
            add(issue(field, "must be trimmed and contain 1 to $maximumLength characters"))
        }
    }

    private fun MutableList<CommunityValidationIssue>.validateDescription(value: String, field: String) {
        if (value.length > DESCRIPTION_MAX_LENGTH) add(issue(field, "must contain at most 1024 characters"))
    }

    private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    private fun issue(field: String, message: String): CommunityValidationIssue =
        CommunityValidationIssue(field, message)

    private const val ID_MIN_LENGTH: Int = 1
    private const val ID_MAX_LENGTH: Int = 64
    private const val INVITE_MIN_LENGTH: Int = 1
    private const val INVITE_MAX_LENGTH: Int = 64
    private const val FILE_ID_MIN_LENGTH: Int = 1
    private const val FILE_ID_MAX_LENGTH: Int = 128
    private const val NAME_MAX_LENGTH: Int = 32
    private const val PRONOUNS_MAX_LENGTH: Int = 24
    private const val DESCRIPTION_MAX_LENGTH: Int = 1024
    private const val COLOUR_MAX_LENGTH: Int = 128
    private const val SLOWMODE_MIN: Long = 0
    private const val SLOWMODE_MAX: Long = 21_600
    private const val DELETE_MESSAGES_MIN: Long = 0
    private const val DELETE_MESSAGES_MAX: Long = 604_800
    private const val INVITE_USES_MIN: Long = 1
    private const val INVITE_USES_MAX: Long = 100
}
