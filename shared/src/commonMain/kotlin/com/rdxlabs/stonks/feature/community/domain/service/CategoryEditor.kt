package com.rdxlabs.stonks.feature.community.domain.service

import com.rdxlabs.stonks.feature.community.domain.validation.CommunityValidationIssue
import com.rdxlabs.stonks.feature.community.domain.validation.CommunityValidator
import com.rdxlabs.stonks.feature.gateway.domain.model.Category

public class CategoryEditor(
    private val idGenerator: CategoryIdGenerator = RandomCategoryIdGenerator,
) {
    public fun create(
        categories: List<Category>,
        title: String,
    ): CategoryMutationResult {
        val existingIssues = CommunityValidator.validateCategories(categories)
        if (existingIssues.isNotEmpty()) return CategoryMutationResult.Invalid(existingIssues)

        val category = Category(
            id = idGenerator.generate(categories.mapTo(mutableSetOf(), Category::id)),
            title = title,
            channelIds = emptyList(),
        )
        return validated(categories + category)
    }

    public fun rename(
        categories: List<Category>,
        categoryId: String,
        title: String,
    ): CategoryMutationResult {
        val index = categories.indexOfFirst { it.id == categoryId }
        if (index < 0) return missing("categoryId", "category does not exist")

        val updated = categories.toMutableList()
        updated[index] = updated[index].copy(title = title)
        return validated(updated)
    }

    public fun delete(
        categories: List<Category>,
        categoryId: String,
    ): CategoryMutationResult {
        if (categories.none { it.id == categoryId }) return missing("categoryId", "category does not exist")
        return validated(categories.filterNot { it.id == categoryId })
    }

    public fun reorder(
        categories: List<Category>,
        orderedCategoryIds: List<String>,
    ): CategoryMutationResult {
        val idIssues = orderedCategoryIds.flatMapIndexed { index, id ->
            CommunityValidator.validateId(id, "orderedCategoryIds[$index]")
        }
        if (idIssues.isNotEmpty()) return CategoryMutationResult.Invalid(idIssues)
        if (orderedCategoryIds.size != categories.size || orderedCategoryIds.toSet().size != categories.size ||
            orderedCategoryIds.toSet() != categories.map(Category::id).toSet()
        ) {
            return missing("orderedCategoryIds", "must contain every category ID exactly once")
        }

        val byId = categories.associateBy(Category::id)
        return validated(orderedCategoryIds.map { id -> checkNotNull(byId[id]) })
    }

    public fun moveChannel(
        categories: List<Category>,
        channelId: String,
        destinationCategoryId: String?,
        destinationIndex: Int? = null,
    ): CategoryMutationResult {
        val idIssues = CommunityValidator.validateId(channelId, "channelId") +
                (destinationCategoryId?.let { CommunityValidator.validateId(it, "destinationCategoryId") }.orEmpty())
        if (idIssues.isNotEmpty()) return CategoryMutationResult.Invalid(idIssues)
        if (destinationCategoryId == null && destinationIndex != null) {
            return missing("destinationIndex", "requires a destination category")
        }
        if (destinationCategoryId != null && categories.none { it.id == destinationCategoryId }) {
            return missing("destinationCategoryId", "category does not exist")
        }

        val withoutChannel = categories.map { category ->
            category.copy(channelIds = category.channelIds.filterNot { it == channelId })
        }
        if (destinationCategoryId == null) return validated(withoutChannel)

        val destination = checkNotNull(withoutChannel.firstOrNull { it.id == destinationCategoryId })
        val index = destinationIndex ?: destination.channelIds.size
        if (index !in 0..destination.channelIds.size) {
            return missing("destinationIndex", "must be a valid insertion index")
        }

        return validated(withoutChannel.map { category ->
            if (category.id != destinationCategoryId) {
                category
            } else {
                val channels = category.channelIds.toMutableList()
                channels.add(index, channelId)
                category.copy(channelIds = channels)
            }
        })
    }

    private fun validated(categories: List<Category>): CategoryMutationResult {
        val issues = CommunityValidator.validateCategories(categories)
        return if (issues.isEmpty()) {
            CategoryMutationResult.Success(categories)
        } else {
            CategoryMutationResult.Invalid(issues)
        }
    }

    private fun missing(field: String, message: String): CategoryMutationResult.Invalid =
        CategoryMutationResult.Invalid(listOf(CommunityValidationIssue(field, message)))
}
