package com.rdxlabs.stonks.android.di

import android.content.Context
import com.rdxlabs.stonks.android.BuildConfig
import com.rdxlabs.stonks.android.core.SharedPreferencesKeyValueStore
import com.rdxlabs.stonks.core.persistence.KeyValueStore
import com.rdxlabs.stonks.feature.authentication.data.repository.AuthenticationRepositoryFactory
import com.rdxlabs.stonks.feature.authentication.data.storage.AndroidSecureSessionStoreFactory
import com.rdxlabs.stonks.feature.authentication.domain.repository.AuthenticationRepository
import com.rdxlabs.stonks.feature.authentication.domain.repository.SecureSessionStore
import com.rdxlabs.stonks.feature.community.data.repository.CommunityRepositoryFactory
import com.rdxlabs.stonks.feature.community.domain.repository.CommunityRepository
import com.rdxlabs.stonks.feature.deployment.data.repository.DeploymentRepositoryFactory
import com.rdxlabs.stonks.feature.deployment.domain.repository.DeploymentRepository
import com.rdxlabs.stonks.feature.gateway.data.repository.GatewayRepositoryFactory
import com.rdxlabs.stonks.feature.gateway.domain.repository.GatewayRepository
import com.rdxlabs.stonks.feature.messaging.data.repository.MessagingRepositoryFactory
import com.rdxlabs.stonks.feature.messaging.domain.repository.MessagingRepository
import com.rdxlabs.stonks.feature.settings.account.data.repository.AccountSecurityRepositoryFactory
import com.rdxlabs.stonks.feature.settings.account.domain.repository.AccountSecurityRepository
import com.rdxlabs.stonks.feature.settings.preferences.data.repository.ClientPreferencesRepositoryFactory
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.ClientPreferences
import com.rdxlabs.stonks.feature.settings.preferences.domain.repository.ClientPreferencesRepository
import com.rdxlabs.stonks.feature.settings.privacy.data.repository.PrivacySettingsRepositoryFactory
import com.rdxlabs.stonks.feature.settings.privacy.domain.repository.PrivacySettingsRepository
import com.rdxlabs.stonks.feature.settings.profile.data.repository.ProfileRepositoryFactory
import com.rdxlabs.stonks.feature.settings.profile.domain.repository.ProfileRepository
import com.rdxlabs.stonks.feature.settings.session.data.repository.SessionSettingsRepositoryFactory
import com.rdxlabs.stonks.feature.settings.session.domain.repository.SessionSettingsRepository
import com.rdxlabs.stonks.feature.voice.data.repository.VoiceRepositoryFactory
import com.rdxlabs.stonks.feature.voice.domain.repository.VoiceRepository
import com.rdxlabs.stonks.android.voice.VoiceSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Manual dependency container for the Android app shell. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val keyValueStore: KeyValueStore by lazy { SharedPreferencesKeyValueStore(appContext) }

    val secureSessionStore: SecureSessionStore by lazy {
        AndroidSecureSessionStoreFactory.create(appContext)
    }

    val deploymentRepository: DeploymentRepository by lazy {
        DeploymentRepositoryFactory.create(
            store = keyValueStore,
            clientName = CLIENT_NAME,
            clientVersion = BuildConfig.VERSION_NAME,
        )
    }

    val authenticationRepository: AuthenticationRepository by lazy {
        AuthenticationRepositoryFactory.create(
            sessionStore = secureSessionStore,
            clientName = CLIENT_NAME,
        )
    }

    val gatewayRepository: GatewayRepository by lazy {
        GatewayRepositoryFactory.createMobile(sessionStore = secureSessionStore)
    }

    val messagingRepository: MessagingRepository by lazy {
        MessagingRepositoryFactory.create(sessionStore = secureSessionStore)
    }

    val communityRepository: CommunityRepository by lazy {
        CommunityRepositoryFactory.create(sessionStore = secureSessionStore)
    }

    val voiceRepository: VoiceRepository by lazy {
        VoiceRepositoryFactory.create(sessionStore = secureSessionStore)
    }

    /** Shared room owner: the call must survive home-shell navigation. */
    val voiceSessionController: VoiceSessionController by lazy {
        VoiceSessionController(appContext)
    }

    val accountSecurityRepository: AccountSecurityRepository by lazy {
        AccountSecurityRepositoryFactory.create(sessionStore = secureSessionStore)
    }

    val sessionSettingsRepository: SessionSettingsRepository by lazy {
        SessionSettingsRepositoryFactory.create(sessionStore = secureSessionStore)
    }

    val profileRepository: ProfileRepository by lazy {
        ProfileRepositoryFactory.create(sessionStore = secureSessionStore)
    }

    val privacySettingsRepository: PrivacySettingsRepository by lazy {
        PrivacySettingsRepositoryFactory.create(sessionStore = secureSessionStore)
    }

    val clientPreferencesRepository: ClientPreferencesRepository by lazy {
        ClientPreferencesRepositoryFactory.create(store = keyValueStore)
    }

    private val preferencesScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutableClientPreferences = MutableStateFlow(ClientPreferences.defaults())
    val clientPreferences: StateFlow<ClientPreferences> = mutableClientPreferences.asStateFlow()

    init {
        preferencesScope.launch {
            val result = clientPreferencesRepository.get()
            if (result is com.rdxlabs.stonks.core.error.OperationResult.Success) {
                mutableClientPreferences.value = result.value
            }
        }
    }

    fun refreshClientPreferences(preferences: ClientPreferences) {
        mutableClientPreferences.value = preferences
    }

    private companion object {
        const val CLIENT_NAME = "Stonks-Android"
    }
}
