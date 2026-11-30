package com.rdxlabs.stonks.feature.community.domain.model

import com.rdxlabs.stonks.feature.gateway.domain.model.Category

public data class CategoryReplacementRequest(
    val categories: List<Category>,
)
