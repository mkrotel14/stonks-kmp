package com.rdxlabs.stonks.feature.community.domain.service

import com.rdxlabs.stonks.feature.community.domain.validation.CommunityValidationIssue
import com.rdxlabs.stonks.feature.gateway.domain.model.Category

public sealed interface CategoryMutationResult {
    public data class Success(val categories: List<Category>) : CategoryMutationResult

    public data class Invalid(val issues: List<CommunityValidationIssue>) : CategoryMutationResult
}
