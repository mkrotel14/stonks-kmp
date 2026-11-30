package com.rdxlabs.stonks.feature.community.domain.service

import com.rdxlabs.stonks.feature.community.domain.validation.CommunityValidationIssue
import com.rdxlabs.stonks.feature.gateway.domain.model.Category
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CategoryEditorTest {
    @Test
    fun createAppendsEmptyCategoryUsingInjectedIdAndExistingIds() {
        var receivedIds: Set<String>? = null
        val editor = CategoryEditor { existingIds ->
            receivedIds = existingIds
            "generated9"
        }
        val existing = categories()

        val result = editor.create(existing, "New category").success()

        assertEquals(setOf("cat1", "cat2"), receivedIds)
        assertEquals(existing + Category("generated9", "New category", emptyList()), result)
        assertEquals(existing, categories())
    }

    @Test
    fun createRejectsInvalidExistingDataGeneratedIdsAndTitles() {
        val invalidExisting = listOf(Category("cat-1", "First", emptyList()))
        var called = false
        val editor = CategoryEditor {
            called = true
            "generated9"
        }

        assertFields(editor.create(invalidExisting, "New"), "categories[0].id")
        assertFalse(called)
        assertFields(CategoryEditor { "bad-id" }.create(emptyList(), "New"), "categories[0].id")
        assertFields(CategoryEditor { "generated9" }.create(emptyList(), ""), "categories[0].title")
        assertFields(CategoryEditor { "cat1" }.create(categories(), "New"), "categories")
    }

    @Test
    fun renameChangesOnlyTheRequestedCategoryAndValidatesTitle() {
        val original = categories()

        assertEquals(
            listOf(original[0], original[1].copy(title = "Renamed")),
            CategoryEditor().rename(original, "cat2", "Renamed").success(),
        )
        assertFields(CategoryEditor().rename(original, "missing", "Name"), "categoryId")
        assertFields(CategoryEditor().rename(original, "cat1", " bad"), "categories[0].title")
    }

    @Test
    fun deleteRemovesTheCategoryAndItsMembershipOrReportsNotFound() {
        val original = categories()

        assertEquals(listOf(original[1]), CategoryEditor().delete(original, "cat1").success())
        assertFields(CategoryEditor().delete(original, "missing"), "categoryId")
    }

    @Test
    fun reorderRequiresEveryCategoryExactlyOnceAndPreservesCategoryObjects() {
        val original = categories()

        assertEquals(
            listOf(original[1], original[0]),
            CategoryEditor().reorder(original, listOf("cat2", "cat1")).success()
        )
        assertEquals(emptyList(), CategoryEditor().reorder(emptyList(), emptyList()).success())
        assertFields(CategoryEditor().reorder(original, listOf("cat1")), "orderedCategoryIds")
        assertFields(CategoryEditor().reorder(original, listOf("cat1", "cat1")), "orderedCategoryIds")
        assertFields(CategoryEditor().reorder(original, listOf("cat1", "other")), "orderedCategoryIds")
        assertFields(CategoryEditor().reorder(original, listOf("cat1", "bad-id")), "orderedCategoryIds[1]")
    }

    @Test
    fun moveChannelMovesAcrossCategoriesAndSupportsStartMiddleEndAndDefaultAppend() {
        val original = categories()
        val editor = CategoryEditor()

        assertEquals(
            listOf(
                original[0].copy(channelIds = listOf("channel1")),
                original[1].copy(channelIds = listOf("channel2"))
            ),
            editor.moveChannel(original, "channel2", "cat2", 0).success(),
        )
        assertEquals(
            listOf(original[0], original[1].copy(channelIds = listOf("channel3"))),
            editor.moveChannel(original, "channel3", "cat2").success(),
        )
        val destinationWithChannels = listOf(
            original[0],
            original[1].copy(channelIds = listOf("channel3", "channel4")),
        )
        assertEquals(
            listOf(
                original[0].copy(channelIds = listOf("channel2")),
                original[1].copy(channelIds = listOf("channel3", "channel1", "channel4")),
            ),
            editor.moveChannel(destinationWithChannels, "channel1", "cat2", 1).success(),
        )
        assertEquals(
            listOf(
                original[0].copy(channelIds = listOf("channel2")),
                original[1].copy(channelIds = listOf("channel3", "channel4", "channel1"))
            ),
            editor.moveChannel(destinationWithChannels, "channel1", "cat2", 2).success(),
        )
    }

    @Test
    fun movingWithinSameCategoryComputesInsertionAfterRemoval() {
        val original = listOf(Category("cat1", "First", listOf("one", "two", "three")))

        assertEquals(
            listOf(Category("cat1", "First", listOf("two", "three", "one"))),
            CategoryEditor().moveChannel(original, "one", "cat1", 2).success(),
        )
        assertFields(CategoryEditor().moveChannel(original, "one", "cat1", 3), "destinationIndex")
    }

    @Test
    fun nullDestinationMakesAChannelUncategorizedEvenWhenItWasAbsent() {
        val original = categories()

        assertEquals(
            listOf(original[0].copy(channelIds = listOf("channel2")), original[1]),
            CategoryEditor().moveChannel(original, "channel1", null).success(),
        )
        assertEquals(original, CategoryEditor().moveChannel(original, "unknown1", null).success())
        assertFields(CategoryEditor().moveChannel(original, "channel1", null, 0), "destinationIndex")
    }

    @Test
    fun moveRejectsInvalidIdsMissingDestinationAndOutOfRangeIndices() {
        val original = categories()

        assertFields(
            CategoryEditor().moveChannel(original, "bad-id", "also-bad", 0),
            "channelId",
            "destinationCategoryId"
        )
        assertFields(CategoryEditor().moveChannel(original, "channel1", "missing", 0), "destinationCategoryId")
        assertFields(CategoryEditor().moveChannel(original, "channel1", "cat2", -1), "destinationIndex")
        assertFields(CategoryEditor().moveChannel(original, "channel1", "cat2", 1), "destinationIndex")
    }

    @Test
    fun mutationsFailWhenTheyWouldRetainDuplicateChannelMembership() {
        val duplicateMembership = listOf(
            Category("cat1", "First", listOf("same")),
            Category("cat2", "Second", listOf("same")),
        )

        assertFields(CategoryEditor().rename(duplicateMembership, "cat1", "Renamed"), "categories")
        assertFields(CategoryEditor().reorder(duplicateMembership, listOf("cat2", "cat1")), "categories")
        assertEquals(
            listOf(Category("cat1", "First", emptyList()), Category("cat2", "Second", listOf("same"))),
            CategoryEditor().moveChannel(duplicateMembership, "same", "cat2").success(),
        )
    }

    @Test
    fun randomCategoryIdsHaveExpectedShapeAndAvoidExistingIds() {
        val generated = buildSet {
            repeat(500) {
                val id = RandomCategoryIdGenerator.generate(this)
                assertEquals(16, id.length)
                assertTrue(id.all { char -> char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' }, id)
                assertFalse(id in this, id)
                add(id)
            }
        }

        assertEquals(500, generated.size)
        val next = RandomCategoryIdGenerator.generate(generated)
        assertFalse(next in generated)
    }

    private fun categories(): List<Category> = listOf(
        Category("cat1", "First", listOf("channel1", "channel2")),
        Category("cat2", "Second", emptyList()),
    )

    private fun CategoryMutationResult.success(): List<Category> =
        assertIs<CategoryMutationResult.Success>(this).categories

    private fun assertFields(result: CategoryMutationResult, vararg expected: String) {
        val issues = assertIs<CategoryMutationResult.Invalid>(result).issues
        assertEquals(expected.toList(), issues.map(CommunityValidationIssue::field), issues.toString())
    }
}
