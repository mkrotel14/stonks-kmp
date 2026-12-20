package com.rdxlabs.stonks.android.home.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.rdxlabs.stonks.android.BuildConfig
import com.rdxlabs.stonks.android.di.AppContainer
import com.rdxlabs.stonks.android.home.model.HomeUiMapper
import com.rdxlabs.stonks.android.home.model.UiChannel
import com.rdxlabs.stonks.android.home.model.UiVoiceParticipant
import com.rdxlabs.stonks.android.home.presentation.HomeViewModel
import com.rdxlabs.stonks.android.home.presentation.VoiceViewModel
import com.rdxlabs.stonks.android.home.ui.sheets.ChannelActionsSheet
import com.rdxlabs.stonks.android.home.ui.sheets.MembersSheet
import com.rdxlabs.stonks.android.home.ui.settings.AccountScreen
import com.rdxlabs.stonks.android.home.ui.settings.AppearanceScreen
import com.rdxlabs.stonks.android.home.ui.settings.ChannelOverviewScreen
import com.rdxlabs.stonks.android.home.ui.settings.ChannelPermissionsScreen
import com.rdxlabs.stonks.android.home.ui.settings.ChannelRolePermissionsScreen
import com.rdxlabs.stonks.android.home.ui.settings.ChannelSettingsScreen
import com.rdxlabs.stonks.android.home.ui.settings.InvitesScreen
import com.rdxlabs.stonks.android.home.ui.settings.LanguageScreen
import com.rdxlabs.stonks.android.home.ui.settings.NotificationsScreen
import com.rdxlabs.stonks.android.home.ui.settings.PermissionsScreen
import com.rdxlabs.stonks.android.home.ui.settings.PrivacyScreen
import com.rdxlabs.stonks.android.home.ui.settings.RolesScreen
import com.rdxlabs.stonks.android.home.ui.settings.ServerOverviewScreen
import com.rdxlabs.stonks.android.home.ui.settings.ServerSettingsScreen
import com.rdxlabs.stonks.android.home.ui.settings.SessionsScreen
import com.rdxlabs.stonks.android.home.ui.settings.SoundboardScreen
import com.rdxlabs.stonks.android.home.ui.settings.UserSettingsScreen
import com.rdxlabs.stonks.android.home.ui.settings.VoiceVideoScreen
import com.rdxlabs.stonks.android.navigation.ChannelChat
import com.rdxlabs.stonks.android.navigation.ChannelOverview
import com.rdxlabs.stonks.android.navigation.ChannelPermissions
import com.rdxlabs.stonks.android.navigation.ChannelRolePermissions
import com.rdxlabs.stonks.android.navigation.ChannelSettings
import com.rdxlabs.stonks.android.navigation.Conversation
import com.rdxlabs.stonks.android.navigation.MessagesTab
import com.rdxlabs.stonks.android.navigation.Navigator
import com.rdxlabs.stonks.android.navigation.Profile
import com.rdxlabs.stonks.android.navigation.ServerChannels
import com.rdxlabs.stonks.android.navigation.ServerInvites
import com.rdxlabs.stonks.android.navigation.ServerOverview
import com.rdxlabs.stonks.android.navigation.ServerRoles
import com.rdxlabs.stonks.android.navigation.ServerSettings
import com.rdxlabs.stonks.android.navigation.ServersTab
import com.rdxlabs.stonks.android.navigation.SettingsAccount
import com.rdxlabs.stonks.android.navigation.SettingsAppearance
import com.rdxlabs.stonks.android.navigation.SettingsLanguage
import com.rdxlabs.stonks.android.navigation.SettingsNotifications
import com.rdxlabs.stonks.android.navigation.SettingsPermissions
import com.rdxlabs.stonks.android.navigation.SettingsPrivacy
import com.rdxlabs.stonks.android.navigation.SettingsSessions
import com.rdxlabs.stonks.android.navigation.SettingsSoundboard
import com.rdxlabs.stonks.android.navigation.SettingsVoiceVideo
import com.rdxlabs.stonks.android.navigation.YouTab
import com.rdxlabs.stonks.android.navigation.rememberHomeNavigationState
import com.rdxlabs.stonks.android.voice.VoiceSessionPhase
import com.rdxlabs.stonks.core.error.OperationResult
import com.rdxlabs.stonks.feature.community.domain.model.CreateInviteRequest
import com.rdxlabs.stonks.feature.deployment.domain.model.Deployment
import com.rdxlabs.stonks.feature.gateway.domain.model.ConnectionPhase
import kotlinx.coroutines.launch

private fun Activity?.shouldShowMicRationale(): Boolean =
    this != null && ActivityCompat.shouldShowRequestPermissionRationale(
        this,
        Manifest.permission.RECORD_AUDIO,
    )

/**
 * Focused-layout home on Navigation 3: three top-level tabs (Messages,
 * Servers, You), each with its own back stack. Explorers are real
 * destinations — conversations and channel chats push onto their tab's stack,
 * so system back walks the hierarchy and tab selection always reflects the
 * visible content. The voice dock and now-playing card persist across all
 * navigation; only members and channel actions remain sheets.
 */
@Composable
fun HomeShellScreen(
    deployment: Deployment,
    container: AppContainer,
    onLogout: () -> Unit,
) {
    val homeViewModel: HomeViewModel = viewModel(
        key = "home-${deployment.url}",
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    deployment,
                    container.gatewayRepository,
                    container.communityRepository,
                )
            }
        },
    )
    val snapshot by homeViewModel.snapshot.collectAsStateWithLifecycle()
    val status by homeViewModel.status.collectAsStateWithLifecycle()
    val directories by homeViewModel.directories.collectAsStateWithLifecycle()
    val memberCounts by homeViewModel.memberCounts.collectAsStateWithLifecycle()

    val voiceViewModel: VoiceViewModel = viewModel(
        key = "voice-${deployment.url}",
        factory = viewModelFactory {
            initializer {
                VoiceViewModel(
                    deployment,
                    container.voiceRepository,
                    container.voiceSessionController,
                )
            }
        },
    )
    val voiceSession by voiceViewModel.session.collectAsStateWithLifecycle()
    val activeSpeakers by voiceViewModel.activeSpeakerIds.collectAsStateWithLifecycle()
    val musicPlayback by voiceViewModel.music.collectAsStateWithLifecycle()

    val navigationState = rememberHomeNavigationState()
    val navigator = remember { Navigator(navigationState) }

    var membersSheetFor by remember { mutableStateOf<String?>(null) }
    var channelActionsFor by remember { mutableStateOf<Pair<String, UiChannel>?>(null) }
    var inviteCode by remember { mutableStateOf<String?>(null) }
    var overlayHeight by remember { mutableIntStateOf(0) }
    val composerSlot = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val scope = rememberCoroutineScope()

    val context = LocalContext.current
    var pendingVoiceChannel by remember { mutableStateOf<UiChannel?>(null) }
    var micRationaleFor by remember { mutableStateOf<UiChannel?>(null) }
    var micPermanentlyDenied by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val channel = pendingVoiceChannel
        pendingVoiceChannel = null
        when {
            granted && channel != null -> voiceViewModel.connect(channel)
            !granted && !(context as? Activity).shouldShowMicRationale() ->
                micPermanentlyDenied = true

            else -> Unit
        }
    }

    fun joinVoiceChannel(channel: UiChannel) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        when {
            granted -> voiceViewModel.connect(channel)
            (context as? Activity).shouldShowMicRationale() -> micRationaleFor = channel
            else -> {
                pendingVoiceChannel = channel
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) voiceViewModel.toggleCamera()
    }

    val screenShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            voiceViewModel.setScreenSharing(true, result.data)
        }
    }

    fun toggleVoiceCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) voiceViewModel.toggleCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    fun toggleVoiceScreenShare() {
        if (voiceSession.screenSharing) {
            voiceViewModel.setScreenSharing(false, null)
        } else {
            val projectionManager = context.getSystemService(
                android.media.projection.MediaProjectionManager::class.java,
            )
            screenShareLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    val currentKey = navigationState.backStacks[navigationState.topLevelRoute]?.lastOrNull()
        ?: MessagesTab
    val immersive = when (currentKey) {
        MessagesTab, ServersTab, YouTab, is Conversation, is ServerChannels, is ChannelChat -> false
        else -> true
    }
    val voiceActive = voiceSession.phase != VoiceSessionPhase.IDLE
    val showOverlay = !immersive || voiceActive

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            CompositionLocalProvider(
                LocalBottomOverlayHeight provides if (showOverlay) overlayHeight else 0,
                LocalComposerSlot provides composerSlot,
            ) {
            val live = snapshot
            if (live == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (status.phase == ConnectionPhase.FAILED) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "The connection to the server failed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = homeViewModel::reconnect) {
                                Text("Retry")
                            }
                        }
                    } else {
                        CircularProgressIndicator()
                    }
                }
            } else {
                val servers = HomeUiMapper.servers(live, deployment, memberCounts)
                val voiceParticipants = remember(live, activeSpeakers) {
                    live.voiceStates.mapValues { (_, state) ->
                        state.participants.keys.map { userId ->
                            val user = live.users[userId]
                            UiVoiceParticipant(
                                id = userId,
                                name = user?.let { it.displayName ?: it.username } ?: "Unknown user",
                                avatarUrl = user?.let {
                                    com.rdxlabs.stonks.android.home.model.MediaUrls.avatar(
                                        deployment,
                                        it.id,
                                        it.avatar,
                                    )
                                },
                                speaking = userId in activeSpeakers,
                            )
                        }.sortedBy { it.name }
                    }.filterValues { it.isNotEmpty() }
                }
                val entryProvider = entryProvider<NavKey> {
                    entry<MessagesTab> {
                        ConversationsScreen(
                            conversations = HomeUiMapper.conversations(live, deployment),
                            friends = HomeUiMapper.friends(live, deployment),
                            onOpenConversation = { navigator.navigate(Conversation(it.id)) },
                        )
                    }

                    entry<Conversation> { key ->
                        val conversation = HomeUiMapper.conversations(live, deployment)
                            .firstOrNull { it.id == key.conversationId }
                        if (conversation == null) {
                            MissingEntry()
                        } else {
                            ChatDetailScreen(
                                deployment = deployment,
                                container = container,
                                currentUserId = live.currentUser.id,
                                conversation = conversation,
                                onBack = navigator::goBack,
                            )
                        }
                    }

                    entry<ServersTab> {
                        LaunchedEffect(Unit) {
                            live.servers.keys.forEach(homeViewModel::loadServerMembers)
                        }
                        val activeServerId = navigationState.backStacks[ServersTab]
                            ?.lastOrNull { it is ServerChannels || it is ChannelChat }
                            ?.let { (it as? ServerChannels)?.serverId ?: (it as ChannelChat).serverId }
                        ServersScreen(
                            servers = servers,
                            activeServerId = activeServerId,
                            onSelectServer = { navigator.navigate(ServerChannels(it.id)) },
                            onCreateServer = { },
                            onJoinServer = { },
                        )
                    }

                    entry<ServerChannels> { key ->
                        val server = servers.firstOrNull { it.id == key.serverId }
                        if (server == null) {
                            MissingEntry()
                        } else {
                            val activeChannelId = navigationState.backStacks[ServersTab]
                                ?.filterIsInstance<ChannelChat>()
                                ?.lastOrNull { it.serverId == key.serverId }
                                ?.channelId
                            ChannelListScreen(
                                serverName = server.name,
                                categories = HomeUiMapper.channels(live, key.serverId),
                                activeChannelId = activeChannelId,
                                connectedVoiceChannelId = voiceSession.channelId.takeIf {
                                    voiceSession.phase == VoiceSessionPhase.CONNECTING ||
                                        voiceSession.phase == VoiceSessionPhase.CONNECTED ||
                                        voiceSession.phase == VoiceSessionPhase.RECONNECTING
                                },
                                voiceParticipants = voiceParticipants,
                                onBack = navigator::goBack,
                                onOpenMembers = { membersSheetFor = key.serverId },
                                onSelectChannel = { channel ->
                                    if (channel.voice) {
                                        joinVoiceChannel(channel)
                                    } else {
                                        navigator.navigate(ChannelChat(key.serverId, channel.id))
                                    }
                                },
                                onChannelActions = { channelActionsFor = key.serverId to it },
                            )
                        }
                    }

                    entry<ChannelChat> { key ->
                        val server = servers.firstOrNull { it.id == key.serverId }
                        val channel = HomeUiMapper.channels(live, key.serverId)
                            .flatMap { it.channels }
                            .firstOrNull { it.id == key.channelId }
                        if (server == null || channel == null) {
                            MissingEntry()
                        } else {
                            ChannelChatScreen(
                                deployment = deployment,
                                container = container,
                                currentUserId = live.currentUser.id,
                                serverId = server.id,
                                serverName = server.name,
                                channelId = channel.id,
                                channelName = channel.name,
                                categories = HomeUiMapper.channels(live, key.serverId),
                                onSelectChannel = { target ->
                                    if (target.voice) {
                                        joinVoiceChannel(target)
                                    } else {
                                        navigator.replaceTop(ChannelChat(server.id, target.id))
                                    }
                                },
                                onOpenMembers = { membersSheetFor = server.id },
                                onOpenServerSettings = {
                                    navigator.navigate(ServerSettings(server.id))
                                },
                                onOpenChannelSettings = {
                                    navigator.navigate(ChannelSettings(server.id, channel.id))
                                },
                            )
                        }
                    }

                    entry<YouTab> {
                        UserSettingsScreen(
                            profile = HomeUiMapper.profile(live, deployment),
                            version = BuildConfig.VERSION_NAME,
                            onBack = navigator::goBack,
                            onOpenAccount = { navigator.navigate(SettingsAccount) },
                            onOpenProfile = { navigator.navigate(Profile) },
                            onOpenSessions = { navigator.navigate(SettingsSessions) },
                            onOpenAppearance = { navigator.navigate(SettingsAppearance) },
                            onOpenPrivacy = { navigator.navigate(SettingsPrivacy) },
                            onOpenVoiceVideo = { navigator.navigate(SettingsVoiceVideo) },
                            onOpenSoundboard = { navigator.navigate(SettingsSoundboard) },
                            onOpenNotifications = { navigator.navigate(SettingsNotifications) },
                            onOpenLanguage = { navigator.navigate(SettingsLanguage) },
                            onOpenPermissions = { navigator.navigate(SettingsPermissions) },
                            onLogout = onLogout,
                        )
                    }

                    entry<Profile> {
                        ProfileScreen(
                            deployment = deployment,
                            container = container,
                            userId = live.currentUser.id,
                            onBack = navigator::goBack,
                        )
                    }

                    entry<SettingsAccount> {
                        AccountScreen(deployment, container, onBack = navigator::goBack)
                    }

                    entry<SettingsSessions> {
                        SessionsScreen(deployment, container, onBack = navigator::goBack)
                    }

                    entry<SettingsPrivacy> {
                        PrivacyScreen(deployment, container, onBack = navigator::goBack)
                    }

                    entry<SettingsAppearance> {
                        AppearanceScreen(container, onBack = navigator::goBack)
                    }

                    entry<SettingsNotifications> {
                        NotificationsScreen(container, onBack = navigator::goBack)
                    }

                    entry<SettingsVoiceVideo> {
                        VoiceVideoScreen(container, onBack = navigator::goBack)
                    }

                    entry<SettingsSoundboard> {
                        SoundboardScreen(container, onBack = navigator::goBack)
                    }

                    entry<SettingsLanguage> {
                        LanguageScreen(container, onBack = navigator::goBack)
                    }

                    entry<SettingsPermissions> {
                        PermissionsScreen(onBack = navigator::goBack)
                    }

                    entry<ServerSettings> { key ->
                        val server = servers.firstOrNull { it.id == key.serverId }
                        if (server == null) {
                            MissingEntry()
                        } else {
                            ServerSettingsScreen(
                                serverName = server.name,
                                onBack = navigator::goBack,
                                onOpenOverview = { navigator.navigate(ServerOverview(server.id)) },
                                onOpenRoles = { navigator.navigate(ServerRoles(server.id)) },
                                onOpenInvites = { navigator.navigate(ServerInvites(server.id)) },
                            )
                        }
                    }

                    entry<ChannelSettings> { key ->
                        val channel = HomeUiMapper.channels(live, key.serverId)
                            .flatMap { it.channels }
                            .firstOrNull { it.id == key.channelId }
                        if (channel == null) {
                            MissingEntry()
                        } else {
                            ChannelSettingsScreen(
                                channelName = channel.name,
                                onBack = navigator::goBack,
                                onOpenOverview = { navigator.navigate(ChannelOverview(channel.id)) },
                                onOpenPermissions = {
                                    navigator.navigate(ChannelPermissions(channel.id))
                                },
                            )
                        }
                    }

                    entry<ServerOverview> { key ->
                        val server = servers.firstOrNull { it.id == key.serverId }
                        if (server == null) {
                            MissingEntry()
                        } else {
                            ServerOverviewScreen(
                                deployment = deployment,
                                container = container,
                                server = server,
                                onBack = navigator::goBack,
                            )
                        }
                    }

                    entry<ChannelOverview> { key ->
                        val channel = live.channels[key.channelId]?.let { found ->
                            UiChannel(
                                id = found.id,
                                name = found.name ?: "channel",
                                voice = found.voice,
                                description = found.description,
                                nsfw = found.nsfw,
                            )
                        }
                        if (channel == null) {
                            MissingEntry()
                        } else {
                            ChannelOverviewScreen(
                                deployment = deployment,
                                container = container,
                                channel = channel,
                                onBack = navigator::goBack,
                            )
                        }
                    }

                    entry<ServerRoles> { key ->
                        val server = servers.firstOrNull { it.id == key.serverId }
                        if (server == null) {
                            MissingEntry()
                        } else {
                            RolesScreen(
                                deployment = deployment,
                                container = container,
                                server = server,
                                onBack = navigator::goBack,
                            )
                        }
                    }

                    entry<ServerInvites> { key ->
                        val server = servers.firstOrNull { it.id == key.serverId }
                        if (server == null) {
                            MissingEntry()
                        } else {
                            InvitesScreen(
                                deployment = deployment,
                                container = container,
                                server = server,
                                onBack = navigator::goBack,
                            )
                        }
                    }

                    entry<ChannelPermissions> { key ->
                        val channel = live.channels[key.channelId]?.let { found ->
                            UiChannel(
                                id = found.id,
                                name = found.name ?: "channel",
                                voice = found.voice,
                                description = found.description,
                                nsfw = found.nsfw,
                            )
                        }
                        if (channel == null) {
                            MissingEntry()
                        } else {
                            ChannelPermissionsScreen(
                                deployment = deployment,
                                container = container,
                                channel = channel,
                                onBack = navigator::goBack,
                                onOpenRole = { roleId ->
                                    navigator.navigate(ChannelRolePermissions(channel.id, roleId))
                                },
                            )
                        }
                    }

                    entry<ChannelRolePermissions> { key ->
                        val channel = live.channels[key.channelId]?.let { found ->
                            UiChannel(
                                id = found.id,
                                name = found.name ?: "channel",
                                voice = found.voice,
                                description = found.description,
                                nsfw = found.nsfw,
                            )
                        }
                        if (channel == null) {
                            MissingEntry()
                        } else {
                            ChannelRolePermissionsScreen(
                                deployment = deployment,
                                container = container,
                                channel = channel,
                                roleId = key.roleId,
                                onBack = navigator::goBack,
                            )
                        }
                    }
                }
                NavDisplay(
                    entries = navigationState.toDecoratedEntries(entryProvider),
                    onBack = { navigator.goBack() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            }

            if (showOverlay) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(with(LocalDensity.current) { overlayHeight.toDp() } + 56.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.45f to MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                                1f to MaterialTheme.colorScheme.background,
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .onGloballyPositioned { overlayHeight = it.size.height },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (voiceActive) {
                        musicPlayback?.takeIf { it.active }?.let { playback ->
                            MusicNowPlayingCard(
                                state = playback,
                                onControl = voiceViewModel::controlMusic,
                                onSeek = voiceViewModel::seekMusic,
                            )
                        }
                        VoiceDock(
                            state = voiceSession,
                            participants = remember(snapshot, voiceSession.channelId, activeSpeakers) {
                                val channelId = voiceSession.channelId ?: return@remember emptyList()
                                val live = snapshot ?: return@remember emptyList()
                                live.voiceStates[channelId]?.participants?.keys.orEmpty().map { userId ->
                                    val user = live.users[userId]
                                    UiVoiceParticipant(
                                        id = userId,
                                        name = user?.let { it.displayName ?: it.username } ?: "Unknown user",
                                        avatarUrl = user?.let {
                                            com.rdxlabs.stonks.android.home.model.MediaUrls.avatar(
                                                deployment,
                                                it.id,
                                                it.avatar,
                                            )
                                        },
                                        speaking = userId in activeSpeakers,
                                    )
                                }.sortedBy { it.name }
                            },
                            onToggleCamera = ::toggleVoiceCamera,
                            onToggleScreenShare = ::toggleVoiceScreenShare,
                            onOpenSoundboard = { navigator.navigate(SettingsSoundboard) },
                            onToggleMute = voiceViewModel::toggleMute,
                            onToggleDeafen = voiceViewModel::toggleDeafen,
                            onDisconnect = voiceViewModel::disconnect,
                        )
                    }
                    composerSlot.value?.invoke()
                    if (!immersive) {
                        FloatingHomeNavBar(
                            currentTab = navigationState.topLevelRoute,
                            onSelectTab = { tab ->
                                if (tab == navigationState.topLevelRoute) {
                                    navigator.reselectTab(tab)
                                } else {
                                    navigator.navigate(tab)
                                }
                            },
                            avatar = {
                                val name = snapshot?.let {
                                    HomeUiMapper.profile(it, deployment).displayName
                                } ?: "?"
                                val avatarUrl = snapshot?.let {
                                    HomeUiMapper.profile(it, deployment).avatarUrl
                                }
                                StonksAvatar(name, avatarUrl, size = 20.dp)
                            },
                        )
                    }
                }
            }
        }
    }

    val liveSnapshot = snapshot ?: return

    membersSheetFor?.let { serverId ->
        LaunchedEffect(serverId) {
            homeViewModel.loadServerMembers(serverId)
        }
        val directory = directories[serverId]
        val groups = remember(liveSnapshot, deployment, serverId, directory) {
            if (directory != null) HomeUiMapper.membersFromDirectory(liveSnapshot, deployment, serverId, directory)
            else HomeUiMapper.members(liveSnapshot, deployment, serverId)
        }
        MembersSheet(
            serverName = liveSnapshot.servers[serverId]?.name ?: "Members",
            groups = groups,
            onDismiss = { membersSheetFor = null },
        )
    }

    channelActionsFor?.let { (serverId, channel) ->
        ChannelActionsSheet(
            channel = channel,
            onDismiss = { channelActionsFor = null },
            onCreateInvite = {
                channelActionsFor = null
                scope.launch {
                    val result = container.communityRepository.createInvite(
                        deployment,
                        channel.id,
                        CreateInviteRequest(),
                    )
                    if (result is OperationResult.Success) {
                        inviteCode = result.value.code
                    }
                }
            },
            onOpenSettings = {
                channelActionsFor = null
                navigator.navigate(ChannelSettings(serverId, channel.id))
            },
        )
    }

    inviteCode?.let { code ->
        AlertDialog(
            onDismissRequest = { inviteCode = null },
            confirmButton = {
                TextButton(onClick = { inviteCode = null }) { Text("Done") }
            },
            title = { Text("Invite created") },
            text = {
                SelectionContainer {
                    Text("Share this invite code: $code")
                }
            },
        )
    }

    micRationaleFor?.let { channel ->
        AlertDialog(
            onDismissRequest = { micRationaleFor = null },
            confirmButton = {
                TextButton(onClick = {
                    micRationaleFor = null
                    pendingVoiceChannel = channel
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { micRationaleFor = null }) { Text("Not now") }
            },
            title = { Text("Microphone access") },
            text = {
                Text("Stonks needs your microphone so others in ${channel.name} can hear you.")
            },
        )
    }

    if (micPermanentlyDenied) {
        AlertDialog(
            onDismissRequest = { micPermanentlyDenied = false },
            confirmButton = {
                TextButton(onClick = {
                    micPermanentlyDenied = false
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                }) { Text("Open settings") }
            },
            dismissButton = {
                TextButton(onClick = { micPermanentlyDenied = false }) { Text("Cancel") }
            },
            title = { Text("Microphone blocked") },
            text = {
                Text("Enable the microphone in system settings to join voice channels.")
            },
        )
    }
}

@Composable
private fun MissingEntry() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = "This content is no longer available.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
