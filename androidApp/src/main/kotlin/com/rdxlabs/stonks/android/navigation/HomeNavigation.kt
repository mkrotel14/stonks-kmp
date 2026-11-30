package com.rdxlabs.stonks.android.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@Serializable
data object MessagesTab : NavKey

@Serializable
data class Conversation(val conversationId: String) : NavKey

@Serializable
data object ServersTab : NavKey

@Serializable
data class ServerChannels(val serverId: String) : NavKey

@Serializable
data class ChannelChat(val serverId: String, val channelId: String) : NavKey

@Serializable
data object YouTab : NavKey

@Serializable
data object Profile : NavKey

@Serializable
data object SettingsAccount : NavKey

@Serializable
data object SettingsSessions : NavKey

@Serializable
data object SettingsPrivacy : NavKey

@Serializable
data object SettingsAppearance : NavKey

@Serializable
data object SettingsNotifications : NavKey

@Serializable
data object SettingsVoiceVideo : NavKey

@Serializable
data object SettingsSoundboard : NavKey

@Serializable
data object SettingsLanguage : NavKey

@Serializable
data object SettingsPermissions : NavKey

@Serializable
data class ServerSettings(val serverId: String) : NavKey

@Serializable
data class ServerOverview(val serverId: String) : NavKey

@Serializable
data class ServerRoles(val serverId: String) : NavKey

@Serializable
data class ServerInvites(val serverId: String) : NavKey

@Serializable
data class ChannelSettings(val serverId: String, val channelId: String) : NavKey

@Serializable
data class ChannelOverview(val channelId: String) : NavKey

@Serializable
data class ChannelPermissions(val channelId: String) : NavKey

@Serializable
data class ChannelRolePermissions(val channelId: String, val roleId: String? = null) : NavKey

val TOP_LEVEL_TABS: Set<NavKey> = linkedSetOf(MessagesTab, ServersTab, YouTab)

private val homeSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(MessagesTab::class, MessagesTab.serializer())
            subclass(Conversation::class, Conversation.serializer())
            subclass(ServersTab::class, ServersTab.serializer())
            subclass(ServerChannels::class, ServerChannels.serializer())
            subclass(ChannelChat::class, ChannelChat.serializer())
            subclass(YouTab::class, YouTab.serializer())
            subclass(Profile::class, Profile.serializer())
            subclass(SettingsAccount::class, SettingsAccount.serializer())
            subclass(SettingsSessions::class, SettingsSessions.serializer())
            subclass(SettingsPrivacy::class, SettingsPrivacy.serializer())
            subclass(SettingsAppearance::class, SettingsAppearance.serializer())
            subclass(SettingsNotifications::class, SettingsNotifications.serializer())
            subclass(SettingsVoiceVideo::class, SettingsVoiceVideo.serializer())
            subclass(SettingsSoundboard::class, SettingsSoundboard.serializer())
            subclass(SettingsLanguage::class, SettingsLanguage.serializer())
            subclass(SettingsPermissions::class, SettingsPermissions.serializer())
            subclass(ServerSettings::class, ServerSettings.serializer())
            subclass(ServerOverview::class, ServerOverview.serializer())
            subclass(ServerRoles::class, ServerRoles.serializer())
            subclass(ServerInvites::class, ServerInvites.serializer())
            subclass(ChannelSettings::class, ChannelSettings.serializer())
            subclass(ChannelOverview::class, ChannelOverview.serializer())
            subclass(ChannelPermissions::class, ChannelPermissions.serializer())
            subclass(ChannelRolePermissions::class, ChannelRolePermissions.serializer())
        }
    }
}

/**
 * Back-stack state for the home shell, from the Navigation 3 multiple-back-
 * stacks recipe: one stack per top-level tab, "exit through home" so the user
 * always leaves the app from the start tab.
 */
class NavigationState(
    val startRoute: NavKey,
    topLevelRoute: MutableState<NavKey>,
    val backStacks: Map<NavKey, NavBackStack<NavKey>>,
) {
    var topLevelRoute: NavKey by topLevelRoute

    @Composable
    fun toDecoratedEntries(
        entryProvider: (NavKey) -> NavEntry<NavKey>,
    ): List<NavEntry<NavKey>> {
        val decoratedEntries = backStacks.mapValues { (_, stack) ->
            val decorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
            )
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators = decorators,
                entryProvider = entryProvider,
            )
        }
        return topLevelRoutesInUse().flatMap { decoratedEntries[it] ?: emptyList() }
    }

    private fun topLevelRoutesInUse(): List<NavKey> =
        if (topLevelRoute == startRoute) {
            listOf(startRoute)
        } else {
            listOf(startRoute, topLevelRoute)
        }
}

class Navigator(val state: NavigationState) {

    fun navigate(key: NavKey) {
        if (key in state.backStacks.keys) {
            state.topLevelRoute = key
        } else {
            state.backStacks[state.topLevelRoute]?.add(key)
        }
    }

    fun reselectTab(key: NavKey) {
        val stack = state.backStacks[key] ?: return
        while (stack.size > 1) stack.removeLastOrNull()
        state.topLevelRoute = key
    }

    fun replaceTop(key: NavKey) {
        if (key in state.backStacks.keys) {
            state.topLevelRoute = key
            return
        }
        val stack = state.backStacks[state.topLevelRoute] ?: return
        if (stack.size > 1) {
            stack.removeLastOrNull()
        }
        stack.add(key)
    }

    fun goBack() {
        val stack = state.backStacks[state.topLevelRoute] ?: return
        if (stack.size > 1) {
            stack.removeLastOrNull()
        } else if (state.topLevelRoute != state.startRoute) {
            state.topLevelRoute = state.startRoute
        }
    }
}

@Composable
fun rememberHomeNavigationState(): NavigationState {
    val topLevelRoute = remember { mutableStateOf<NavKey>(MessagesTab) }
    val backStacks = TOP_LEVEL_TABS.associateWith { key ->
        rememberNavBackStack(homeSavedStateConfiguration, key)
    }
    return remember { NavigationState(MessagesTab, topLevelRoute, backStacks) }
}
