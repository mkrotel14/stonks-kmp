package com.rdxlabs.stonks.android.home.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeEmailRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangePasswordRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.ChangeUsernameRequest
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaStatus
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountUiState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val email: String? = null,
    val mfa: MfaStatus? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

/** Account settings: account info plus credential changes. */
class AccountViewModel(
    private val deployment: Deployment,
    private val repository: AccountSecurityRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            when (val result = repository.getAccountInfo(deployment)) {
                is OperationResult.Success -> mutableState.update {
                    it.copy(loading = false, email = result.value.email)
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(loading = false, errorMessage = result.error.message)
                }
            }
            val mfa = repository.getMfaStatus(deployment)
            if (mfa is OperationResult.Success) {
                mutableState.update { it.copy(mfa = mfa.value) }
            }
        }
    }

    fun changeUsername(username: String, password: String) = runOperation(
        block = { repository.changeUsername(deployment, ChangeUsernameRequest(username, password)) },
        success = "Username updated.",
    )

    fun changeEmail(email: String, password: String) = runOperation(
        block = { repository.changeEmail(deployment, ChangeEmailRequest(email, password)) },
        success = "Email updated.",
    )

    fun changePassword(newPassword: String, currentPassword: String) = runOperation(
        block = {
            repository.changePassword(deployment, ChangePasswordRequest(newPassword, currentPassword))
        },
        success = "Password changed.",
    )

    fun dismissMessages() {
        mutableState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    private fun runOperation(block: suspend () -> OperationResult<Unit>, success: String) {
        viewModelScope.launch {
            mutableState.update { it.copy(busy = true, errorMessage = null, successMessage = null) }
            when (val result = block()) {
                is OperationResult.Success -> mutableState.update {
                    it.copy(busy = false, successMessage = success)
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(busy = false, errorMessage = result.error.message)
                }
            }
        }
    }
}
