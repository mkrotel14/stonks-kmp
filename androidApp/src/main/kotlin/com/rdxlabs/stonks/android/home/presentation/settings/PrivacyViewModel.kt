package com.rdxlabs.stonks.android.home.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.privacy.domain.model.BlockedUser
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.PrivacySettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PrivacyUiState(
    val loading: Boolean = true,
    val blockedUsers: List<BlockedUser> = emptyList(),
    val errorMessage: String? = null,
)

/** Privacy settings: blocked user list with unblock. */
class PrivacyViewModel(
    private val deployment: Deployment,
    private val repository: PrivacySettingsRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(PrivacyUiState())
    val state: StateFlow<PrivacyUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            when (val result = repository.listBlockedUsers(deployment)) {
                is OperationResult.Success -> mutableState.update {
                    it.copy(loading = false, blockedUsers = result.value, errorMessage = null)
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(loading = false, errorMessage = result.error.message)
                }
            }
        }
    }

    fun unblock(userId: String) {
        viewModelScope.launch {
            when (val result = repository.unblockUser(deployment, userId)) {
                is OperationResult.Success -> mutableState.update { current ->
                    current.copy(
                        blockedUsers = current.blockedUsers.filterNot { it.id == userId },
                    )
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(errorMessage = result.error.message)
                }
            }
        }
    }

    fun dismissError() {
        mutableState.update { it.copy(errorMessage = null) }
    }
}
