package com.rdxlabs.stonks.android.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class NavigatorTest {

    private fun navigation(): Pair<NavigationState, Navigator> {
        val state = NavigationState(
            startRoute = MessagesTab,
            topLevelRoute = mutableStateOf(MessagesTab),
            backStacks = linkedMapOf(
                MessagesTab to NavBackStack(MessagesTab),
                ServersTab to NavBackStack(ServersTab),
                YouTab to NavBackStack(YouTab),
            ),
        )
        return state to Navigator(state)
    }

    @Test
    fun `navigating to a pushed key adds it to the current tab stack`() {
        val (state, navigator) = navigation()

        navigator.navigate(ServersTab)
        navigator.navigate(ServerChannels("server-1"))
        navigator.navigate(ChannelChat("server-1", "channel-1"))

        assertEquals(
            listOf<NavKey>(ServersTab, ServerChannels("server-1"), ChannelChat("server-1", "channel-1")),
            state.backStacks[ServersTab]?.toList(),
        )
    }

    @Test
    fun `navigating to a top level tab switches stacks without touching them`() {
        val (state, navigator) = navigation()
        navigator.navigate(Conversation("dm-1"))

        navigator.navigate(ServersTab)

        assertEquals(ServersTab, state.topLevelRoute)
        assertEquals(listOf<NavKey>(MessagesTab, Conversation("dm-1")), state.backStacks[MessagesTab]?.toList())
        assertEquals(listOf<NavKey>(ServersTab), state.backStacks[ServersTab]?.toList())
    }

    @Test
    fun `back pops the inner stack before switching tabs`() {
        val (state, navigator) = navigation()
        navigator.navigate(ServersTab)
        navigator.navigate(ServerChannels("server-1"))

        navigator.goBack()

        assertEquals(ServersTab, state.topLevelRoute)
        assertEquals(listOf<NavKey>(ServersTab), state.backStacks[ServersTab]?.toList())
    }

    @Test
    fun `back at a tab root returns to the start tab`() {
        val (state, navigator) = navigation()
        navigator.navigate(YouTab)

        navigator.goBack()

        assertEquals(MessagesTab, state.topLevelRoute)
        assertEquals(listOf<NavKey>(YouTab), state.backStacks[YouTab]?.toList())
    }

    @Test
    fun `back at the start tab root does nothing`() {
        val (state, navigator) = navigation()

        navigator.goBack()

        assertEquals(MessagesTab, state.topLevelRoute)
        assertEquals(listOf<NavKey>(MessagesTab), state.backStacks[MessagesTab]?.toList())
    }

    @Test
    fun `replaceTop swaps the current entry keeping the stack below`() {
        val (state, navigator) = navigation()
        navigator.navigate(ServersTab)
        navigator.navigate(ServerChannels("server-1"))
        navigator.navigate(ChannelChat("server-1", "channel-1"))

        navigator.replaceTop(ChannelChat("server-1", "channel-2"))

        assertEquals(
            listOf<NavKey>(ServersTab, ServerChannels("server-1"), ChannelChat("server-1", "channel-2")),
            state.backStacks[ServersTab]?.toList(),
        )
    }

    @Test
    fun `replaceTop on a tab root pushes instead of replacing the root`() {
        val (state, navigator) = navigation()
        navigator.navigate(ServersTab)

        navigator.replaceTop(ServerChannels("server-1"))

        assertEquals(
            listOf<NavKey>(ServersTab, ServerChannels("server-1")),
            state.backStacks[ServersTab]?.toList(),
        )
    }

    @Test
    fun `reselecting a tab pops it to its root`() {
        val (state, navigator) = navigation()
        navigator.navigate(ServersTab)
        navigator.navigate(ServerChannels("server-1"))
        navigator.navigate(ChannelChat("server-1", "channel-1"))

        navigator.reselectTab(ServersTab)

        assertEquals(ServersTab, state.topLevelRoute)
        assertEquals(listOf<NavKey>(ServersTab), state.backStacks[ServersTab]?.toList())
    }
}
