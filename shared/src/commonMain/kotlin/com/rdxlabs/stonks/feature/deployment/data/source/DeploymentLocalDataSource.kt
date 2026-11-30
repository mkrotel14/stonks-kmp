package com.rdxlabs.stonks.feature.deployment.data.source

import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.deployment.data.dto.StoredDeploymentDto
import com.rdxlabs.stonks.feature.deployment.data.mapper.StoredDeploymentMapper
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import kotlinx.serialization.json.Json

internal class DeploymentLocalDataSource(
    private val store: KeyValueStore,
    private val json: Json,
) {
    suspend fun load(): Deployment? = store.read(STORAGE_KEY)?.let { encoded ->
        StoredDeploymentMapper.toDomain(json.decodeFromString<StoredDeploymentDto>(encoded))
    }

    suspend fun save(deployment: Deployment) {
        val encoded = json.encodeToString(StoredDeploymentDto.serializer(), StoredDeploymentMapper.toDto(deployment))
        store.write(STORAGE_KEY, encoded)
    }

    suspend fun clear() {
        store.remove(STORAGE_KEY)
    }

    private companion object {
        const val STORAGE_KEY: String = "deployment.selection.v1"
    }
}
