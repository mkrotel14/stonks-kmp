package com.rdxlabs.stonks.feature.settings.account.data.source

import com.rdxlabs.stonks.core.error.AppError
import com.rdxlabs.stonks.core.error.AppErrorCode
import com.rdxlabs.stonks.feature.settings.account.data.dto.AccountInfoDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.AccountSecurityErrorDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeEmailRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangePasswordRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ChangeUsernameRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.ConfirmAccountDeletionRequestDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaStatusDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaTicketDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.MfaVerificationDto
import com.rdxlabs.stonks.feature.settings.account.data.dto.TotpSecretDto
import com.rdxlabs.stonks.feature.settings.account.data.mapper.AccountSecurityErrorMapper
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRejection
import com.rdxlabs.stonks.feature.settings.account.data.model.AccountSecurityRemoteException
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

internal class KtorAccountSecurityRemoteDataSource(
    private val client: HttpClient,
) : AccountSecurityRemoteDataSource {
    override suspend fun getAccountInfo(apiUrl: String, sessionToken: String): AccountInfoDto = execute {
        response(
            client.get(endpoint(apiUrl, "/auth/account")) { session(sessionToken) },
            AccountSecurityRemoteOperation.GET_ACCOUNT,
            AccountInfoDto.serializer(),
        )
    }

    override suspend fun getMfaStatus(apiUrl: String, sessionToken: String): MfaStatusDto = execute {
        response(
            client.get(endpoint(apiUrl, "/auth/mfa")) { session(sessionToken) },
            AccountSecurityRemoteOperation.GET_MFA_STATUS,
            MfaStatusDto.serializer(),
        )
    }

    override suspend fun getMfaMethods(apiUrl: String, sessionToken: String): List<String> = execute {
        response(
            client.get(endpoint(apiUrl, "/auth/mfa/methods")) { session(sessionToken) },
            AccountSecurityRemoteOperation.GET_MFA_METHODS,
            ListSerializer(String.serializer()),
        )
    }

    override suspend fun acquireMfaTicket(
        apiUrl: String,
        sessionToken: String,
        verification: MfaVerificationDto,
    ): MfaTicketDto = execute {
        response(
            client.put(endpoint(apiUrl, "/auth/mfa/ticket")) {
                session(sessionToken)
                jsonBody(verification)
            },
            AccountSecurityRemoteOperation.ACQUIRE_MFA_TICKET,
            MfaTicketDto.serializer(),
        )
    }

    override suspend fun viewRecoveryCodes(
        apiUrl: String,
        sessionToken: String,
        mfaTicket: String,
    ): List<String> = execute {
        response(
            client.post(endpoint(apiUrl, "/auth/mfa/recovery")) {
                authenticated(sessionToken, mfaTicket)
            },
            AccountSecurityRemoteOperation.VIEW_RECOVERY_CODES,
            ListSerializer(String.serializer()),
            mfaTicketSent = true,
        )
    }

    override suspend fun regenerateRecoveryCodes(
        apiUrl: String,
        sessionToken: String,
        mfaTicket: String,
    ): List<String> = execute {
        response(
            client.patch(endpoint(apiUrl, "/auth/mfa/recovery")) {
                authenticated(sessionToken, mfaTicket)
            },
            AccountSecurityRemoteOperation.REGENERATE_RECOVERY_CODES,
            ListSerializer(String.serializer()),
            mfaTicketSent = true,
        )
    }

    override suspend fun generateTotpSecret(
        apiUrl: String,
        sessionToken: String,
        mfaTicket: String,
    ): TotpSecretDto = execute {
        response(
            client.post(endpoint(apiUrl, "/auth/mfa/totp")) {
                authenticated(sessionToken, mfaTicket)
            },
            AccountSecurityRemoteOperation.GENERATE_TOTP_SECRET,
            TotpSecretDto.serializer(),
            mfaTicketSent = true,
        )
    }

    override suspend fun enableTotp(
        apiUrl: String,
        sessionToken: String,
        verification: MfaVerificationDto,
    ) {
        empty(AccountSecurityRemoteOperation.ENABLE_TOTP) {
            client.put(endpoint(apiUrl, "/auth/mfa/totp")) {
                session(sessionToken)
                jsonBody(verification)
            }
        }
    }

    override suspend fun disableTotp(apiUrl: String, sessionToken: String, mfaTicket: String) {
        empty(AccountSecurityRemoteOperation.DISABLE_TOTP, mfaTicketSent = true) {
            client.delete(endpoint(apiUrl, "/auth/mfa/totp")) { authenticated(sessionToken, mfaTicket) }
        }
    }

    override suspend fun changeUsername(
        apiUrl: String,
        sessionToken: String,
        request: ChangeUsernameRequestDto,
    ) {
        empty(AccountSecurityRemoteOperation.CHANGE_USERNAME) {
            client.patch(endpoint(apiUrl, "/users/@me/username")) {
                session(sessionToken)
                jsonBody(request)
            }
        }
    }

    override suspend fun changeEmail(
        apiUrl: String,
        sessionToken: String,
        request: ChangeEmailRequestDto,
        mfaTicket: String?,
    ) {
        empty(AccountSecurityRemoteOperation.CHANGE_EMAIL, mfaTicketSent = mfaTicket != null) {
            client.patch(endpoint(apiUrl, "/auth/account/change/email")) {
                session(sessionToken)
                optionalMfaTicket(mfaTicket)
                jsonBody(request)
            }
        }
    }

    override suspend fun changePassword(
        apiUrl: String,
        sessionToken: String,
        request: ChangePasswordRequestDto,
        mfaTicket: String?,
    ) {
        empty(AccountSecurityRemoteOperation.CHANGE_PASSWORD, mfaTicketSent = mfaTicket != null) {
            client.patch(endpoint(apiUrl, "/auth/account/change/password")) {
                session(sessionToken)
                optionalMfaTicket(mfaTicket)
                jsonBody(request)
            }
        }
    }

    override suspend fun disableAccount(apiUrl: String, sessionToken: String, mfaTicket: String) {
        empty(AccountSecurityRemoteOperation.DISABLE_ACCOUNT, mfaTicketSent = true) {
            client.post(endpoint(apiUrl, "/auth/account/disable")) { authenticated(sessionToken, mfaTicket) }
        }
    }

    override suspend fun requestAccountDeletion(apiUrl: String, sessionToken: String, mfaTicket: String) {
        empty(AccountSecurityRemoteOperation.REQUEST_ACCOUNT_DELETION, mfaTicketSent = true) {
            client.post(endpoint(apiUrl, "/auth/account/delete")) { authenticated(sessionToken, mfaTicket) }
        }
    }

    override suspend fun confirmAccountDeletion(apiUrl: String, request: ConfirmAccountDeletionRequestDto) {
        empty(AccountSecurityRemoteOperation.CONFIRM_ACCOUNT_DELETION) {
            client.put(endpoint(apiUrl, "/auth/account/delete")) { jsonBody(request) }
        }
    }

    private suspend fun empty(
        operation: AccountSecurityRemoteOperation,
        mfaTicketSent: Boolean = false,
        request: suspend () -> HttpResponse,
    ) {
        execute { requireSuccess(request(), operation, mfaTicketSent) }
    }

    private suspend fun <T> response(
        response: HttpResponse,
        operation: AccountSecurityRemoteOperation,
        serializer: KSerializer<T>,
        mfaTicketSent: Boolean = false,
    ): T {
        requireSuccess(response, operation, mfaTicketSent)
        return decode(response, serializer)
    }

    private suspend fun requireSuccess(
        response: HttpResponse,
        operation: AccountSecurityRemoteOperation,
        mfaTicketSent: Boolean,
    ) {
        if (response.status.value in 200..299) return
        val body = try {
            json.decodeFromString(AccountSecurityErrorDto.serializer(), response.bodyAsText())
        } catch (error: CancellationException) {
            throw error
        } catch (_: SerializationException) {
            null
        } catch (_: Throwable) {
            null
        }
        throw AccountSecurityErrorMapper.exception(operation, response.status, body, mfaTicketSent)
    }

    private suspend fun <T> decode(response: HttpResponse, serializer: KSerializer<T>): T = try {
        json.decodeFromString(serializer, response.bodyAsText())
    } catch (_: SerializationException) {
        throw invalidResponse()
    }

    private suspend fun <T> execute(block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: AccountSecurityRemoteException) {
        throw error
    } catch (_: Throwable) {
        throw AccountSecurityRemoteException(
            AppError(AppErrorCode.NETWORK_UNAVAILABLE, "The server is unavailable. Try again.", retryable = true),
            AccountSecurityRejection.OTHER,
        )
    }

    private fun invalidResponse(): AccountSecurityRemoteException = AccountSecurityRemoteException(
        AppError(
            AppErrorCode.SERVER_FAILURE,
            "The server returned an invalid account security response.",
            retryable = false,
        ),
        AccountSecurityRejection.OTHER,
    )

    private fun endpoint(apiUrl: String, path: String): String = "${apiUrl.trimEnd('/')}$path"

    private fun io.ktor.client.request.HttpRequestBuilder.session(token: String) {
        header("x-session-token", token)
    }

    private fun io.ktor.client.request.HttpRequestBuilder.authenticated(sessionToken: String, mfaTicket: String) {
        session(sessionToken)
        header("x-mfa-ticket", mfaTicket)
    }

    private fun io.ktor.client.request.HttpRequestBuilder.optionalMfaTicket(ticket: String?) {
        if (ticket != null) header("x-mfa-ticket", ticket)
    }

    private inline fun <reified T> io.ktor.client.request.HttpRequestBuilder.jsonBody(value: T) {
        contentType(ContentType.Application.Json)
        setBody(value)
    }

    private companion object {
        val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    }
}
