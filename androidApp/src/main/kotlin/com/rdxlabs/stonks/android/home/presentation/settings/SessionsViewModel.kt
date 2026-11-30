package com.rdxlabs.stonks.android.home.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.settings.account.domain.model.MfaVerification
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.session.domain.model.AccountSession
import com.rdxlabs.stonks.feature.settings.session.domain.model.MfaTicket
import com.rdxlabs.stonks.feature.settings.session.domain.repository.SessionSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionsUiState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val sessions: List<AccountSession> = emptyList(),
    val errorMessage: String? = null,
)

/** Session settings: list, rename, and revoke sign-in sessions. */
class SessionsViewModel(
    private val deployment: Deployment,
    private val sessionRepository: SessionSettingsRepository,
    private val accountSecurityRepository: AccountSecurityRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(SessionsUiState())
    val state: StateFlow<SessionsUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            when (val result = sessionRepository.list(deployment)) {
                is OperationResult.Success -> mutableState.update {
                    it.copy(loading = false, sessions = result.value, errorMessage = null)
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(loading = false, errorMessage = result.error.message)
                }
            }
        }
    }

    fun rename(sessionId: String, name: String) {
        viewModelScope.launch {
            mutableState.update { it.copy(busy = true, errorMessage = null) }
            when (val result = sessionRepository.rename(deployment, sessionId, name)) {
                is OperationResult.Success -> mutableState.update { current ->
                    current.copy(
                        busy = false,
                        sessions = current.sessions.map {
                            if (it.id == sessionId) result.value else it
                        },
                    )
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(busy = false, errorMessage = result.error.message)
                }
            }
        }
    }

    fun revoke(sessionId: String, password: String) = revokeWithTicket(password) { ticket ->
        sessionRepository.revoke(deployment, sessionId, ticket)
    }

    fun revokeAllOthers(password: String) = revokeWithTicket(password) { ticket ->
        sessionRepository.revokeAll(deployment, revokeSelf = false, ticket)
    }

    fun dismissError() {
        mutableState.update { it.copy(errorMessage = null) }
    }

    private fun revokeWithTicket(
        password: String,
        block: suspend (MfaTicket) -> OperationResult<Unit>,
    ) {
        viewModelScope.launch {
            mutableState.update { it.copy(busy = true, errorMessage = null) }
            val ticketResult = accountSecurityRepository.acquireMfaTicket(
                deployment,
                MfaVerification.Password(password),
            )
            if (ticketResult is OperationResult.Failure) {
                mutableState.update { it.copy(busy = false, errorMessage = ticketResult.error.message) }
                return@launch
            }
            val ticket = MfaTicket((ticketResult as OperationResult.Success).value.token)
            when (val result = block(ticket)) {
                is OperationResult.Success -> {
                    mutableState.update { it.copy(busy = false) }
                    refresh()
                }

                is OperationResult.Failure -> mutableState.update {
                    it.copy(busy = false, errorMessage = result.error.message)
                }
            }
        }
    }
}
