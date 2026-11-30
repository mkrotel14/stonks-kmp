# Mobile navigation study (2026-11-06, rev. 2)

> **Implemented 2026-11-06.** The lean 3-tab model in section 4 now ships:
> `navigation/HomeNavigation.kt` holds the Nav3 keys, the per-tab back stacks,
> and the `Navigator`; explorers are destinations (`ConversationsScreen`,
> `ServersScreen`, `ChannelListScreen`); the pill is three fixed tabs showing
> the label only on the selected tab; the voice dock and now-playing card
> render across all navigation; only members and channel actions remain
> sheets. The channel-chat header is tappable and opens a channel-picker sheet
> for the current server; switching channels replaces the top entry
> (`Navigator.replaceTop`) so back still walks chat → channel list → servers.
> `NavigatorTest` covers the back-stack contract. Sections 1–3 below remain as
> the record of the problems it solved.

Scope: the Android app's navigation — is it the right model for a
server/community chat client, and what should change. Revision 2 adds
on-device verification (Pixel 6 emulator, Android 36, debug build) and
replaces the earlier proposal with a leaner 3-tab model based on the observed
behavior and design review.

## 1. What exists today

Entry flow (`AppRoot.kt`): server selection → login/MFA/onboarding → home.
Conditional navigation driven by auth state — appropriate, since auth screens
are not destinations the user returns to.

Home (`home/ui/HomeShellScreen.kt`): a **focused layout** — exactly one content
area at a time — plus a floating icon-only pill (`BottomOverlay.kt`) with four
positions whose meaning changes with context:

1. **Servers** — `Icons.Default.Add` (a plus); opens `ServersSheet`.
2. **Middle** — `Icons.Default.Tag` (#); opens `ChannelsSheet` inside a server,
   `MessagesSheet` (DMs/friends) on the home context.
3. **Chat/Home** — a home icon when outside a server, a chat bubble inside
   one; jumps back to the active conversation or the entry page.
4. **You** (avatar) — opens settings as an immersive destination.

Explorers (servers, channels, messages, members) are **modal sheets over the
live conversation**. History is a hand-rolled
`remember { mutableStateListOf<HomeContent>() }` with a `Crossfade` and one
`BackHandler`; conversations swap instead of stack (`navigateChat`). The app
depends on Navigation 3 and ships a `TopLevelBackStack` recipe class, but
**production code uses neither** — only the unit test does.

## 2. Verified behavior on device (2026-11-06)

Built and exercised on the emulator; each observation reproduced:

1. On the entry page, the **third tab shows a home icon, selected** — the tab
   is selected for the page you are already on, which is fine, but…
2. Opening a DM from the messages (#) sheet lands in the conversation with the
   **third tab selected, still showing the home icon**. The tab that actually
   led here (#) shows no selection.
3. Selecting a server from the servers (+) sheet skips the channel list
   entirely and lands in the server's first channel — the **third tab now
   shows a chat-bubble icon**, selected. Same position, new meaning, no
   transition or explanation.
4. Opening the channels (#) sheet and picking a different channel lands in
   that channel with the **chat tab selected again — never the channels tab
   you navigated through**. The # tab is only ever "selected" while its sheet
   is open; the moment the selection takes effect, selection jumps elsewhere.
5. System back from a channel ejects to the entry page. Worse, the third tab
   **keeps showing the chat icon on the entry page**, because the icon follows
   `activeServer != null`, not the visible content. You can be "Home" with a
   chat icon selected.

So the four tabs are really two different navigation systems fighting: tabs 1
and 2 are sheet triggers (not destinations), tab 3 is a chameleon that always
ends up selected regardless of where you navigated from, and tab 4 is the only
honest destination. The user's instinct is correct: this is a 3-tab app with a
confused fourth wheel, and the sheets are doing navigation's job.

## 3. What the sheets should and should not do

Material sheets are for **contextual, dismissable information and actions** —
not for primary wayfinding. Judged by that rule:

- **Servers / Channels / Messages sheets: misused.** These are the app's
  primary object lists. Users visit them deliberately, browse, and drill in —
  destination behavior. As sheets they can't be deep-linked, don't survive
  process death, hijack the back button for dismissal instead of hierarchy,
  and force the pill's icons to lie about what they open.
- **Members list, channel/message action sheets, invite-created dialog:
  correct.** Contextual information about the thing on screen; dismiss and
  you're back where you were. These stay sheets.

## 4. The lean model: 3 tabs, honest destinations, full Navigation 3

Three top-level tabs, each owning its own back stack (the Navigation 3
multiple-back-stacks pattern — the already-shipped `TopLevelBackStack` was
built for exactly this, after fixing its `removeLast()` tab-switch bug):

**Tab 1 — Messages** (chat bubble, stable icon)
Root: the conversations list (DMs, saved notes, friends) — what today hides
inside `MessagesSheet`. Tapping a conversation *pushes* the chat onto this
tab's stack; back returns to the list. This is the "proper navigation that
shows the messages" — a list → detail hierarchy instead of a sheet.

**Tab 2 — Servers** (grid/server glyph — never a plus)
Root: the server list, with create/join actions at the top (absorbing the
entry page's dead-end action cards). Tapping a server *pushes its channel
list* as a real destination — no more silent drop into the first channel.
Tapping a channel pushes the channel chat. Back walks the hierarchy in
reverse: chat → channel list → server list. Voice channels join in place
(voice is not a screen) and gain a text-chat entry point, closing the gap
noted in rev. 1.

**Tab 3 — You** (avatar)
Settings root, pushing settings pages. Unchanged — already the most correct
tab.

What this eliminates and why it is better:

- **The chameleon tab is gone.** There is no third contextual Home/Chat
  position. Selection state becomes truthful by construction: the selected tab
  is always the tab whose stack contains the visible content.
- **"Where's my conversation?" is answered by per-tab back stacks.** A channel
  chat lives on the Servers stack; a DM on the Messages stack. Switching tabs
  and coming back returns you to exactly the chat you left — the quick-jump
  "chat tab" is unnecessary because you can never lose the chat.
- **Back means "up", not "out".** Chat → list → root follows the spatial model
  every Android user already has, instead of ejecting to the entry page.
- **The entry page dissolves.** Its three action cards (create/join/settings)
  are absorbed by the Servers list and the You tab; the logo screen was a
  placeholder, not a place.
- **Sheets shrink to their real role** (section 3): members, actions, dialogs.
- **The adaptive story falls out for free.** With Nav3 destinations, the
  wide-screen version is a `ListDetailSceneStrategy`: server list + channels +
  chat in two/three panes, members as a supporting pane. None of that is
  reachable while explorers are sheets over a hand-rolled history.

Implementation notes:

- Make `HomeContent` a set of `NavKey`s rendered by `NavDisplay`, with a
  saveable back stack — this also fixes the rev. 1 findings (state lost on
  rotation/process death, no transitions, no predictive back, no deep-link
  path for notification taps and invite links).
- Fix `TopLevelBackStack.removeLast()`: it reassigns `topLevelKey` to the
  map's last key even when popping an *inner* entry (silent tab switch);
  existing tests do not cover that path.
- Tab icons are stable per position; tapping the active tab pops to its root
  (standard behavior).
- Sheets that remain (members, actions) can stay plain state-driven overlays —
  they are not navigation and need no back-stack entry.

## 5. Recommended sequence

1. Adopt Navigation 3 for the home shell: `NavDisplay` + saveable multi-tab
   back stacks; fix `TopLevelBackStack.removeLast()` and its tests.
2. Convert the three explorer sheets into destinations: Messages list (tab 1
   root), Servers list (tab 2 root) + channel list (pushed), chat (pushed).
   Remove the contextual third tab and the entry page.
3. Replace the Servers tab icon; keep tab icons stable per position.
4. Let back walk the hierarchy (chat → channel list → server list).
5. Fold the remaining sheets (members, channel/message actions) back into
   pure information overlays.
6. Add the adaptive list-detail scenes for tablets/foldables once the graph
   is real.

The design instinct in the current build — conversations as the persistent
context, bottom-reach navigation, sheets for quick switching — was pointing
the right direction. The lean model keeps that instinct and removes the parts
that fight it: the contextual tab, the sheet-based wayfinding, and the
hand-rolled back stack underneath.
