package com.rdxlabs.stonks.android.home.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileFieldEdit
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileSnapshot
import com.rdxlabs.stonks.feature.settings.profile.domain.model.ProfileUpdate
import com.rdxlabs.stonks.feature.settings.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileEditUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val snapshot: ProfileSnapshot? = null,
    val errorMessage: String? = null,
    val saved: Boolean = false,
)

/** Profile settings: fetch and update the signed-in user's profile. */
class ProfileEditViewModel(
    private val deployment: Deployment,
    private val userId: String,
    private val repository: ProfileRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ProfileEditUiState())
    val state: StateFlow<ProfileEditUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            when (val result = repository.fetchProfile(deployment, userId)) {
                is OperationResult.Success -> mutableState.update {
                    it.copy(loading = false, snapshot = result.value, errorMessage = null)
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(loading = false, errorMessage = result.error.message)
                }
            }
        }
    }

    fun save(displayName: String, pronouns: String, status: String, about: String) {
        viewModelScope.launch {
            mutableState.update { it.copy(saving = true, errorMessage = null, saved = false) }
            val update = ProfileUpdate(
                displayName = displayName.edit(),
                pronouns = pronouns.edit(),
                statusText = status.edit(),
                profileContent = about.edit(),
            )
            when (val result = repository.updateProfile(deployment, userId, update)) {
                is OperationResult.Success -> mutableState.update {
                    it.copy(saving = false, saved = true)
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(saving = false, errorMessage = result.error.message)
                }
            }
            refresh()
        }
    }

    private fun String.edit(): ProfileFieldEdit<String> =
        if (isBlank()) ProfileFieldEdit.Clear else ProfileFieldEdit.Set(trim())
}
