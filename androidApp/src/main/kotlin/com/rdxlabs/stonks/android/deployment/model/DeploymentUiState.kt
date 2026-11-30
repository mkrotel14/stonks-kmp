package com.rdxlabs.stonks.android.deployment.model

import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment

data class DeploymentUiState(
    val address: String = "",
    val isChecking: Boolean = true,
    val isDiscovering: Boolean = false,
    val savedDeployment: Deployment? = null,
    val errorMessage: String? = null,
)
