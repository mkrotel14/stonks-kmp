package com.rdxlabs.stonks.android.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rdxlabs.stonks.android.home.model.HomeUiMapper
import com.rdxlabs.stonks.android.home.model.UiMemberGroup
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionStatus
import com.rdxlabs.stonks.feature.gateway.domain.model.GatewaySnapshot
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Owns the live gateway connection for the signed-in home shell, plus the
 * full server member directories. The gateway Ready snapshot only carries
 * online members, so complete lists and server member counts come from the
 * REST member directory, fetched once per server and cached here.
 */
class HomeViewModel(
    private val deployment: Deployment,
    private val gatewayRepository: GatewayRepository,
    private val communityRepository: CommunityRepository,
) : ViewModel() {

    val status: StateFlow<ConnectionStatus> = gatewayRepository.status
    val snapshot: StateFlow<GatewaySnapshot?> = gatewayRepository.snapshot

    /** serverId → full member groups (online by role, then offline). */
    private val mutableDirectories = MutableStateFlow<Map<String, List<UiMemberGroup>>>(emptyMap())
    val directories: StateFlow<Map<String, List<UiMemberGroup>>> = mutableDirectories.asStateFlow()

    /** serverId → total member count from the directory. */
    private val mutableMemberCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val memberCounts: StateFlow<Map<String, Int>> = mutableMemberCounts.asStateFlow()

    private val requested = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            gatewayRepository.start(deployment)
        }
    }

    /** Restarts the gateway after a terminal failure (fresh generation). */
    fun reconnect() {
        viewModelScope.launch {
            gatewayRepository.start(deployment)
        }
    }

    fun loadServerMembers(serverId: String) {
        if (!requested.add(serverId)) return
        viewModelScope.launch {
            val result = communityRepository.listMembers(deployment, serverId)
            if (result is OperationResult.Success) {
                mutableMemberCounts.update { it + (serverId to result.value.entries.size) }
                val live = snapshot.value ?: return@launch
                mutableDirectories.update {
                    it + (serverId to HomeUiMapper.membersFromDirectory(live, deployment, serverId, result.value))
                }
            } else {
                requested.remove(serverId)
            }
        }
    }
}
