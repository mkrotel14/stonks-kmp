package com.rdxlabs.stonks.feature.settings.sync.data.source

import com.rdxlabs.stonks.feature.settings.sync.data.dto.FetchSynchronizedSettingsRequestDto
import com.rdxlabs.stonks.feature.settings.sync.data.dto.SynchronizedSettingEntryDto

internal interface SynchronizedSettingsRemoteDataSource {
    suspend fun fetch(
        apiUrl: String,
        token: String,
        request: FetchSynchronizedSettingsRequestDto,
    ): Map<String, SynchronizedSettingEntryDto>

    suspend fun set(
        apiUrl: String,
        token: String,
        values: Map<String, String>,
        timestamp: Long?,
    )
}
