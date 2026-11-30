package com.rdxlabs.stonks.feature.community.domain.validation

import com.rdxlabs.stonks.feature.community.domain.model.BanMemberRequest
import com.rdxlabs.stonks.feature.community.domain.model.CategoryReplacementRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ChannelKind
import com.rdxlabs.stonks.feature.community.domain.model.ChannelUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.MemberEditRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleCreateRequest
import com.rdxlabs.stonks.feature.community.domain.model.RoleUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.ServerUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.SetRolePermissionsRequest
import com.rdxlabs.stonks.feature.gateway.domain.model.Category
import com.rdxlabs.stonks.feature.gateway.domain.model.PermissionOverride
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommunityValidatorTest {
    @Test
    fun idsAcceptOnlyOneToSixtyFourAsciiAlphanumericCharacters() {
        listOf("a", "Z", "0", "a".repeat(64), "A0z9").forEach { value ->
            assertValid(CommunityValidator.validateId(value), value)
        }

        listOf("", "a".repeat(65), "with-dash", "with_space", "é", "１２").forEach { value ->
            assertFields(CommunityValidator.validateId(value), "id")
        }
        assertFields(CommunityValidator.validateId("bad!", "roleId"), "roleId")
    }

    @Test
    fun inviteCodesAcceptOnlyOneToSixtyFourAllowedAsciiCharacters() {
        listOf("a", "A0_-", "x".repeat(64)).forEach { code ->
            assertValid(CommunityValidator.validateInviteCode(code), code)
        }

        listOf("", "x".repeat(65), "has space", "slash/code", "é").forEach { code ->
            assertFields(CommunityValidator.validateInviteCode(code), "code")
        }
    }

    @Test
    fun serverUpdateRequiresAChangeAndValidatesEveryTriStateField() {
        assertFields(CommunityValidator.validate(ServerUpdateRequest()), "request")
        assertValid(CommunityValidator.validate(ServerUpdateRequest(description = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(ServerUpdateRequest(iconFileId = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(ServerUpdateRequest(bannerFileId = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(ServerUpdateRequest(name = FieldUpdate.Set("n"))))
        assertValid(CommunityValidator.validate(ServerUpdateRequest(ownerId = FieldUpdate.Set("Owner9"))))
        assertValid(CommunityValidator.validate(ServerUpdateRequest(discoverable = FieldUpdate.Set(false))))
        assertValid(CommunityValidator.validate(ServerUpdateRequest(analyticsEnabled = FieldUpdate.Set(true))))

        assertFields(CommunityValidator.validate(ServerUpdateRequest(name = FieldUpdate.Clear)), "name")
        assertFields(CommunityValidator.validate(ServerUpdateRequest(ownerId = FieldUpdate.Clear)), "ownerId")
        assertFields(CommunityValidator.validate(ServerUpdateRequest(discoverable = FieldUpdate.Clear)), "discoverable")
        assertFields(
            CommunityValidator.validate(ServerUpdateRequest(analyticsEnabled = FieldUpdate.Clear)),
            "analyticsEnabled"
        )
        assertFields(CommunityValidator.validate(ServerUpdateRequest(name = FieldUpdate.Set(" name"))), "name")
        assertFields(
            CommunityValidator.validate(ServerUpdateRequest(description = FieldUpdate.Set("d".repeat(1025)))),
            "description"
        )
        assertFields(CommunityValidator.validate(ServerUpdateRequest(iconFileId = FieldUpdate.Set(""))), "iconFileId")
        assertFields(
            CommunityValidator.validate(ServerUpdateRequest(bannerFileId = FieldUpdate.Set("f".repeat(129)))),
            "bannerFileId"
        )
        assertFields(CommunityValidator.validate(ServerUpdateRequest(ownerId = FieldUpdate.Set("owner-id"))), "ownerId")
    }

    @Test
    fun namesDescriptionsAndFileIdsHonorExactBoundaries() {
        listOf("n", "n".repeat(32)).forEach { name ->
            assertValid(CommunityValidator.validate(RoleCreateRequest(name)))
            assertValid(CommunityValidator.validate(ChannelCreateRequest(ChannelKind.TEXT, name, "d".repeat(1024))))
        }
        listOf("", " n", "n ", "n".repeat(33)).forEach { name ->
            assertFields(CommunityValidator.validate(RoleCreateRequest(name)), "name")
        }
        assertFields(
            CommunityValidator.validate(ChannelCreateRequest(ChannelKind.VOICE, "voice", "d".repeat(1025))),
            "description",
        )
        assertValid(CommunityValidator.validate(ChannelCreateRequest(ChannelKind.VOICE, "voice", null)))

        listOf("f", "f".repeat(128)).forEach { id ->
            assertValid(CommunityValidator.validate(ChannelUpdateRequest(iconFileId = FieldUpdate.Set(id))))
        }
        listOf("", "f".repeat(129), "file-id", "é").forEach { id ->
            assertFields(
                CommunityValidator.validate(ChannelUpdateRequest(iconFileId = FieldUpdate.Set(id))),
                "iconFileId"
            )
        }
        assertValid(CommunityValidator.validate(ChannelUpdateRequest(iconFileId = FieldUpdate.Clear)))
    }

    @Test
    fun channelUpdateCoversTriStateFieldsAndSlowmodeBoundaries() {
        assertValid(CommunityValidator.validate(ChannelUpdateRequest()))
        assertValid(CommunityValidator.validate(ChannelUpdateRequest(description = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(ChannelUpdateRequest(iconFileId = FieldUpdate.Clear)))
        listOf(0L, 21_600L).forEach { seconds ->
            assertValid(CommunityValidator.validate(ChannelUpdateRequest(slowmodeSeconds = FieldUpdate.Set(seconds))))
        }

        assertFields(CommunityValidator.validate(ChannelUpdateRequest(name = FieldUpdate.Clear)), "name")
        assertFields(CommunityValidator.validate(ChannelUpdateRequest(nsfw = FieldUpdate.Clear)), "nsfw")
        listOf(-1L, 21_601L).forEach { seconds ->
            assertFields(
                CommunityValidator.validate(ChannelUpdateRequest(slowmodeSeconds = FieldUpdate.Set(seconds))),
                "slowmodeSeconds",
            )
        }
        assertValid(CommunityValidator.validate(ChannelUpdateRequest(slowmodeSeconds = FieldUpdate.Clear)))
    }

    @Test
    fun roleRequestsCoverNameColourHoistIconAndRoleIdStates() {
        assertValid(CommunityValidator.validate(RoleUpdateRequest()))
        assertValid(CommunityValidator.validate(RoleUpdateRequest(colour = FieldUpdate.Set("#fff"))))
        assertValid(CommunityValidator.validate(RoleUpdateRequest(colour = FieldUpdate.Set("c".repeat(128)))))
        assertValid(CommunityValidator.validate(RoleUpdateRequest(colour = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(RoleUpdateRequest(iconFileId = FieldUpdate.Clear)))

        assertFields(CommunityValidator.validate(RoleUpdateRequest(name = FieldUpdate.Clear)), "name")
        assertFields(CommunityValidator.validate(RoleUpdateRequest(colour = FieldUpdate.Set(""))), "colour")
        assertFields(CommunityValidator.validate(RoleUpdateRequest(colour = FieldUpdate.Set(" "))), "colour")
        assertFields(
            CommunityValidator.validate(RoleUpdateRequest(colour = FieldUpdate.Set("c".repeat(129)))),
            "colour"
        )
        assertFields(CommunityValidator.validate(RoleUpdateRequest(hoist = FieldUpdate.Clear)), "hoist")
        assertFields(
            CommunityValidator.validate(RoleUpdateRequest(iconFileId = FieldUpdate.Set("bad-id"))),
            "iconFileId"
        )

        assertValid(CommunityValidator.validate(SetRolePermissionsRequest("Role1", PermissionOverride(0, 0))))
        assertFields(
            CommunityValidator.validate(SetRolePermissionsRequest("role-1", PermissionOverride(0, 0))),
            "roleId",
        )
    }

    @Test
    fun emptyMemberEditIsRejectedAndEveryFieldTriStateIsHandled() {
        assertFields(CommunityValidator.validate(MemberEditRequest()), "request")
        assertValid(CommunityValidator.validate(MemberEditRequest(nickname = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(pronouns = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(avatarFileId = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(roleIds = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(timeoutUntil = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(canPublish = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(canReceive = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(voiceChannelId = FieldUpdate.Clear)))
        assertValid(CommunityValidator.validate(MemberEditRequest(nickname = FieldUpdate.Set("n".repeat(32)))))
        assertValid(CommunityValidator.validate(MemberEditRequest(pronouns = FieldUpdate.Set("p".repeat(24)))))
        assertValid(CommunityValidator.validate(MemberEditRequest(roleIds = FieldUpdate.Set(emptyList()))))
        assertValid(CommunityValidator.validate(MemberEditRequest(timeoutUntil = FieldUpdate.Set("2026-01-01T00:00:00Z"))))

        assertFields(CommunityValidator.validate(MemberEditRequest(nickname = FieldUpdate.Set(""))), "nickname")
        assertFields(CommunityValidator.validate(MemberEditRequest(pronouns = FieldUpdate.Set(" p"))), "pronouns")
        assertFields(
            CommunityValidator.validate(MemberEditRequest(pronouns = FieldUpdate.Set("p".repeat(25)))),
            "pronouns"
        )
        assertFields(
            CommunityValidator.validate(MemberEditRequest(avatarFileId = FieldUpdate.Set("avatar!"))),
            "avatarFileId"
        )
        assertFields(
            CommunityValidator.validate(MemberEditRequest(timeoutUntil = FieldUpdate.Set(" "))),
            "timeoutUntil"
        )
        assertFields(
            CommunityValidator.validate(MemberEditRequest(voiceChannelId = FieldUpdate.Set("voice-id"))),
            "voiceChannelId"
        )
    }

    @Test
    fun memberRoleIdsReportIndexedInvalidIdsAndDuplicates() {
        val issues = CommunityValidator.validate(
            MemberEditRequest(roleIds = FieldUpdate.Set(listOf("valid", "bad-id", "valid"))),
        )

        assertFields(issues, "roleIds[1]", "roleIds")
    }

    @Test
    fun banAndInviteNumericAndTextBoundariesAreValidated() {
        listOf(0L, 604_800L).forEach { seconds ->
            assertValid(CommunityValidator.validate(BanMemberRequest("r".repeat(1024), seconds)))
        }
        listOf(-1L, 604_801L).forEach { seconds ->
            assertFields(
                CommunityValidator.validate(BanMemberRequest(deleteMessageSeconds = seconds)),
                "deleteMessageSeconds"
            )
        }
        assertFields(CommunityValidator.validate(BanMemberRequest(reason = "r".repeat(1025))), "reason")
        assertValid(CommunityValidator.validate(BanMemberRequest()))

        listOf(1L, 100L).forEach { uses ->
            assertValid(CommunityValidator.validate(CreateInviteRequest(uses, "2026-01-01T00:00:00Z")))
        }
        listOf(0L, 101L).forEach { uses ->
            assertFields(CommunityValidator.validate(CreateInviteRequest(maximumUses = uses)), "maximumUses")
        }
        assertFields(CommunityValidator.validate(CreateInviteRequest(expiresAt = " ")), "expiresAt")
        assertValid(CommunityValidator.validate(CreateInviteRequest()))
    }

    @Test
    fun categoryReplacementValidatesIdsTitlesAndExclusiveMembership() {
        val valid = listOf(
            Category("cat1", "First", listOf("channel1", "channel2")),
            Category("cat2", "Second", emptyList()),
        )
        assertValid(CommunityValidator.validateCategories(valid))
        assertValid(CommunityValidator.validate(CategoryReplacementRequest(valid)))
        assertValid(CommunityValidator.validateCategories(emptyList()))

        val issues = CommunityValidator.validateCategories(
            listOf(
                Category("bad-id", "", listOf("same", "bad-channel")),
                Category("bad-id", " title", listOf("same")),
            ),
        )
        assertFields(
            issues,
            "categories[0].id",
            "categories[0].title",
            "categories[0].channelIds[1]",
            "categories[1].id",
            "categories[1].title",
            "categories",
            "categories",
        )
        assertEquals(2, issues.count { it.field == "categories" })
    }

    private fun assertValid(issues: List<CommunityValidationIssue>, context: String = "") {
        assertTrue(issues.isEmpty(), "$context: $issues")
    }

    private fun assertFields(issues: List<CommunityValidationIssue>, vararg expected: String) {
        assertEquals(expected.toList(), issues.map(CommunityValidationIssue::field), issues.toString())
    }
}
