package com.rdxlabs.stonks.android.home.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.ChannelUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.model.FieldUpdate
import com.rdxlabs.stonks.feature.community.domain.model.ServerUpdateRequest
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OverviewUiState(
    val name: String,
    val description: String,
    val nsfw: Boolean = false,
    val saving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

/** Server overview editing, backed by the community update endpoint. */
class ServerOverviewViewModel(
    private val deployment: Deployment,
    private val communityRepository: CommunityRepository,
    private val serverId: String,
    initialName: String,
    initialDescription: String,
) : ViewModel() {

    private val mutableState = MutableStateFlow(
        OverviewUiState(name = initialName, description = initialDescription),
    )
    val state: StateFlow<OverviewUiState> = mutableState.asStateFlow()

    fun save(name: String, description: String) {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(saving = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            val result = communityRepository.updateServer(
                deployment,
                serverId,
                ServerUpdateRequest(
                    name = FieldUpdate.Set(name.trim()),
                    description = FieldUpdate.Set(description.trim()),
                ),
            )
            mutableState.update {
                when (result) {
                    is OperationResult.Success -> it.copy(
                        name = result.value.name,
                        description = result.value.description.orEmpty(),
                        saving = false,
                        successMessage = "Server updated.",
                    )

                    is OperationResult.Failure -> it.copy(
                        saving = false,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }
}

/** Channel overview editing, backed by the community update endpoint. */
class ChannelOverviewViewModel(
    private val deployment: Deployment,
    private val communityRepository: CommunityRepository,
    private val channelId: String,
    initialName: String,
    initialDescription: String,
    initialNsfw: Boolean,
) : ViewModel() {

    private val mutableState = MutableStateFlow(
        OverviewUiState(
            name = initialName,
            description = initialDescription,
            nsfw = initialNsfw,
        ),
    )
    val state: StateFlow<OverviewUiState> = mutableState.asStateFlow()

    fun setNsfw(enabled: Boolean) {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(saving = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            val result = communityRepository.updateChannel(
                deployment,
                channelId,
                ChannelUpdateRequest(nsfw = FieldUpdate.Set(enabled)),
            )
            mutableState.update {
                when (result) {
                    is OperationResult.Success -> it.copy(
                        nsfw = result.value.nsfw,
                        saving = false,
                    )

                    is OperationResult.Failure -> it.copy(
                        saving = false,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }

    fun save(name: String, description: String) {
        if (mutableState.value.saving) return
        mutableState.update { it.copy(saving = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            val result = communityRepository.updateChannel(
                deployment,
                channelId,
                ChannelUpdateRequest(
                    name = FieldUpdate.Set(name.trim()),
                    description = FieldUpdate.Set(description.trim()),
                ),
            )
            mutableState.update {
                when (result) {
                    is OperationResult.Success -> it.copy(
                        name = result.value.name ?: it.name,
                        description = result.value.description.orEmpty(),
                        saving = false,
                        successMessage = "Channel updated.",
                    )

                    is OperationResult.Failure -> it.copy(
                        saving = false,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }
}
