package com.rdxlabs.stonks.android.deployment.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.android.deployment.model.DeploymentUiState
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DeploymentViewModel(
    private val repository: DeploymentRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DeploymentUiState())
    val uiState: StateFlow<DeploymentUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            when (val result = repository.loadSaved()) {
                is OperationResult.Success -> _uiState.value = _uiState.value.copy(
                    isChecking = false,
                    savedDeployment = result.value,
                )

                is OperationResult.Failure -> _uiState.value = _uiState.value.copy(
                    isChecking = false,
                    errorMessage = result.error.message,
                )
            }
        }
    }

    fun onAddressChanged(value: String) {
        _uiState.value = _uiState.value.copy(address = value, errorMessage = null)
    }

    fun discover(address: String, onReady: (Deployment) -> Unit) {
        if (_uiState.value.isDiscovering) return
        _uiState.value = _uiState.value.copy(isDiscovering = true, errorMessage = null)
        viewModelScope.launch {
            when (val result = repository.discover(address)) {
                is OperationResult.Success -> {
                    repository.save(result.value)
                    _uiState.value = _uiState.value.copy(
                        isDiscovering = false,
                        savedDeployment = result.value,
                    )
                    onReady(result.value)
                }

                is OperationResult.Failure -> _uiState.value = _uiState.value.copy(
                    isDiscovering = false,
                    errorMessage = result.error.message,
                )
            }
        }
    }

    fun useSaved(onReady: (Deployment) -> Unit) {
        _uiState.value.savedDeployment?.let(onReady)
    }

    fun changeServer(onCleared: () -> Unit) {
        viewModelScope.launch {
            repository.clear()
            _uiState.value = DeploymentUiState(isChecking = false)
            onCleared()
        }
    }
}
