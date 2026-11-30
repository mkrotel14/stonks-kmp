package com.rdxlabs.stonks.feature.authentication.data.mapper

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.core.error.DataException
import com.rdxlabs.stonks.feature.authentication.data.dto.AuthenticatedUserDto
import com.rdxlabs.stonks.feature.authentication.domain.model.AuthenticatedUser

internal object AuthenticatedUserMapper {
    fun toDomain(dto: AuthenticatedUserDto): AuthenticatedUser {
        val id = dto.id?.takeIf(String::isNotBlank) ?: invalidResponse()
        val username = dto.username?.takeIf(String::isNotBlank) ?: invalidResponse()
        return AuthenticatedUser(id, username)
    }

    private fun invalidResponse(): Nothing = throw DataException(
        AppError(
            AppErrorCode.SERVER_FAILURE,
            "The server returned an invalid user response.",
            retryable = false,
        ),
    )
}
