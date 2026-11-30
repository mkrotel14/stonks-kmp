# Shared library roadmap

## Completed foundation

- Publishable `:shared` KMP library for Android, iOS, and common Linux tests.
- Explicit Kotlin public API mode.
- Domain/data feature layering.
- Typed application errors and operation results.
- Platform key-value persistence capability.
- Ktor client foundation with OkHttp, Darwin, and Curl engines.
- Versioned Android artifact and `StonksShared` XCFramework.

## Deployment feature — shared KMP scope complete

Implemented:

- Immutable domain models in individual files.
- Repository contract and focused use cases.
- Typed discovery and persisted DTOs.
- Explicit API-to-domain and storage-to-domain mappers.
- Ktor remote data source with timeout, candidate probing, safe HTTP errors, and typed decoding.
- Local data source using a platform-provided key-value store.
- Repository implementation and factory.
- Saved-deployment refresh with restricted offline fallback.
- Unit tests for parsing, mapping, network behavior, compatibility, and restore policy.

Deferred outside the current shared-logic scope:

- Android Compose deployment presentation. (In progress: `ServerSelectionScreen` with discovery, saved-deployment resume, and server switching exists in `androidApp`.)
- iOS SwiftUI deployment presentation.
- Live official and self-hosted interoperability checks.

## Authentication feature — shared KMP scope complete

Implemented:

- Email/password login domain model and validation.
- MFA challenge and password, recovery-code, and TOTP submissions.
- Typed login, user, onboarding, and error DTOs.
- Request and response mappers that keep session tokens out of public login outcomes.
- Ktor login, MFA, onboarding-state, current-user, onboarding-completion, and logout requests.
- Deployment-keyed `SecureSessionStore` contract for Keystore and Keychain implementations.
- Session establishment, restoration, invalid-credential cleanup, onboarding completion, and local-first logout.
- Repository factory and focused login, MFA, restore, onboarding, and logout use cases.
- Account creation with optional invite and CAPTCHA tokens.
- Email verification, resend verification, and password-reset request/confirmation.
- Android Keystore and Apple Keychain secure-session adapters inside `:shared`.
- Mapper, Ktor data-source, repository, deployment-isolation, cancellation, and validation tests.

Deferred outside the current shared-logic scope:

- Android Compose authentication presentation. (In progress: login, MFA, and onboarding screens plus session restore exist in `androidApp`; sign-up, email verification, and password-reset screens are not built yet.)
- iOS SwiftUI authentication presentation.
- macOS/Xcode validation of the Apple Keychain adapter.
- Live login, MFA, onboarding, restore, and logout interoperability checks.

## Gateway feature — shared KMP scope complete

Implemented:

- Typed connection lifecycle, failure reasons, reconnect policy, and generation ownership.
- Current-user resolution, authenticated WebSocket connection, and complete ready-field URL construction.
- Typed protocol messages and events with bounded payload validation.
- Explicit malformed-known-payload failure while unknown future events remain forward compatible.
- Immutable normalized users, servers, channels, members, unreads, typing, and voice state.
- Reducer cleanup invariants for server, channel, role, member, user, and voice mutations.
- Deployment-keyed credential lookup and cleanup on authentication rejection or remote logout.
- Active-generation-only typing commands, cancellation propagation, and stale-connection suppression.
- Deterministic decoder, mapper, reducer, reconnect, URL, and repository lifecycle tests.

Deferred outside the current shared-logic scope:

- UI connection-state presentation.
- Live Bonfire gateway interoperability verification.
- Message timeline presentation, which remains owned by each platform frontend.

## Permission engine — shared KMP scope complete

Implemented:

- Typed permission constants for every currently supported server, messaging, moderation, and voice capability.
- Safe immutable permission sets with fail-closed raw-mask normalization.
- Backend-compatible allow/deny precedence and deterministic ranked-role ordering.
- Server and channel evaluation against normalized gateway snapshots.
- Owner, privileged-user, saved-message, direct-message, and group-channel policies.
- Active-timeout restriction, malformed-timeout handling, and `ViewChannel` gating.
- Typed unavailable and allowed/denied outcomes instead of UI-oriented booleans or exceptions.
- Focused server/channel query and multi-permission check use cases.
- Deterministic coverage for every permission bit, mask operation, precedence path, special case, missing context, and timeout state.

## Communities feature — verified shared KMP scope complete

Implemented:

- Typed server, channel, category, role, member, moderation, and invite requests/results.
- Strict identifier, name, description, slowmode, file, role-list, invite, and category validation.
- Pure category creation, rename, deletion, ordering, and channel-placement algorithms.
- Authenticated Ktor sources for server/channel updates, role management, member directories and edits, kick/ban, and invite resolve/join/create/list/revoke.
- Response compatibility for canonical, snake-case, camel-case, root/nested role, invite-list wrapper, and empty-mutation forms.
- Deployment-keyed secure-session lookup and rejected-credential cleanup.
- Permission-aware use cases for every repository operation.
- Field-sensitive member authorization, self/owner safeguards, and fail-closed role/member hierarchy enforcement.
- Cancellation propagation and typed validation, authentication, status, network, storage, and malformed-response failures.
- Deterministic domain, mapper, Ktor, repository, and use-case tests.

Not claimed without a verified backend contract:

- Community server creation, deletion, leaving, ownership transfer, or server ordering.
- Role rank mutation/reordering.
- Ban listing and unban.
- A dedicated timeout mutation endpoint.
- Post-creation group-recipient REST mutations.

These operations were absent from the current desktop client and must be mapped from authoritative server API documentation before implementation.

## Messaging feature — verified shared KMP scope complete

Implemented:

- Typed message, author, attachment, embed, system-event, reaction, interaction, masquerade, webhook, flag, pagination, search, reply, and mutation models.
- Strict identifiers, cursor combinations, limits, UTF-8 payload sizes, idempotency keys, emoji, embed, attachment, interaction, masquerade, and flag validation.
- Authenticated Ktor operations for history, nearby messages, single-message fetch, search, send, edit, delete, bulk delete, pinning, acknowledgements, reactions, and attachment upload.
- Permission-aware use cases for reading, sending optional capabilities and mentions, editing, own/other deletion, moderation, pinning, acknowledgements, reactions, and uploads.
- Generation-owned timeline reduction with ordered deduplication, bounded retention, fetch-time gateway replay, optimistic mutations, commit/rollback, nonce reconciliation, gap state, and authoritative deletion handling.
- Full gateway message create, patch, embed append, delete, and reaction mutation decoding before protocol payload detail is discarded.
- Versioned deployment/user/channel-isolated drafts with bounded eviction and safe attachment metadata; credentials, bytes, and platform file references are never persisted.
- Platform-neutral, bounded attachment sources with exact-size verification, deterministic progress, cancellation propagation, and guaranteed cleanup.
- Unknown-safe protocol variants, deployment-keyed secure-session lookup, rejected-credential cleanup, and typed validation/network/storage/server failures.
- Deterministic domain, timeline, authorization, DTO, mapper, Ktor, repository, upload, draft-persistence, and gateway-integration tests.

Deferred outside the current shared-logic scope:

- Compose and SwiftUI message screens, rendering, and platform ViewModels.
- Android and Apple file pickers, clipboard/share integrations, and platform attachment-source adapters.
- Durable offline message caching; current timeline state is an in-memory reducer and drafts are persisted separately.
- Live backend and gateway interoperability checks.

## Settings feature — verified shared KMP scope complete

Implemented:

- Complete typed client-preference schema covering appearance, language and formatting, privacy behavior, notification inputs, media choices, soundboard selection, desktop behavior, and known keybinds.
- Deterministic defaults, strict validation, focused section patches, serialized read-modify-write updates, reset/replace operations, and cancellation propagation.
- Versioned schema-v2 persistence with explicit unversioned/v1 migrations, legacy microphone/noise normalization, malformed/future-schema safety, and deterministic migration tests.
- Account identity and MFA status/methods, password/TOTP/recovery ticket acquisition, recovery-code management, TOTP lifecycle, username/email/password changes, account disable, and account-deletion request/confirmation.
- Secret-bearing account values with redacted string representations; tickets, passwords, codes, and TOTP secrets are transient and never written to ordinary storage.
- Profile fetch/update with explicit unchanged/set/clear semantics, backend-compatible nested patches, typed presence, avatar/background uploads, authoritative Autumn limits, bounded exact-size reads, progress, and guaranteed cleanup.
- Session listing with current-session annotation, rename, MFA-protected single/bulk revocation, current-session safeguards, and local credential cleanup after self-revocation.
- Blocked-user loading and verified-ID unblocking, plus normalized installation-local trusted-domain persistence.
- Opaque synchronized-setting fetch/set support with authoritative timestamp/value tuples, bounded keys/values, and no invented deletion operation.
- Deployment-keyed secure-session access with typed invalid-session, permission-denied, and MFA-rejection handling so permission failures never erase valid credentials.
- Deterministic domain, validation, migration, DTO, mapper, Ktor, repository, upload, secure-session, storage, concurrency, and cancellation tests.

Deferred outside the current shared-logic scope:

- Compose and SwiftUI settings screens, ViewModels, dialogs, QR rendering, and navigation guards.
- Android DataStore and Apple UserDefaults adapters, native file/image pickers, OS theme application, autostart, tray/window, GPU, and key-capture integration.
- Native notification permissions, OS presentation, APNs/FCM token acquisition, click handling, and deep links; shared policy and backend subscription management are owned by the notification feature.
- Voice/video device discovery and media-engine application; typed preferences are available for later native adapters.
- Local soundboard catalog/audio-file management and custom UI-sound playback.
- Live backend, Autumn, and platform secure-storage interoperability checks.

## Notifications feature — verified shared KMP scope complete

Implemented:

- Typed notification decisions, intents, classifications, sound requests, and explicit suppression reasons.
- Deterministic message-only foreground policy matching verified mute, mode, mention, permission, call-start, privacy, title/body, attachment, and sound behavior.
- Direct-user, member-role, `@everyone`, and `@online` recognition with escaped and closed-code-span exclusion.
- Authoritative message suppression flags and fail-closed `ViewChannel` evaluation.
- Platform-neutral gateway coordinator consuming only full message-create mutations, loading current preferences, evaluating policy, applying recent-delivery deduplication, and invoking an injected presenter.
- Supervised, generation-safe coordinator lifecycle with typed settings, evaluation/receipt, and presentation failures.
- Versioned deployment/user/message-isolated receipt persistence with process-wide atomic factory claims, deterministic newest-1,000 retention, corruption safety, and recovery clearing.
- Redacted APNs, FCM, and Web Push subscription models with strict validation.
- Authenticated `POST /push/subscribe` and `POST /push/unsubscribe` repositories with verified backend mapping and precise 401 cleanup versus 403 preservation.
- Deterministic policy, mention, formatting, Unicode bounds, sound, receipt migration/concurrency, coordinator lifecycle, DTO, Ktor, repository, secret-redaction, failure, and cancellation tests.
- `docs/NOTIFICATION_POLICY.md` defining precedence, foreground/background boundaries, bounded deduplication, and platform responsibilities.

Deferred outside the current shared-logic scope:

- Android notification channels, runtime permission flow, FCM token acquisition, native rendering, actions, and deep links.
- Apple UserNotifications permission/categories, APNs token acquisition, native rendering, actions, and deep links.
- Linux/Windows native presenters and notification permission/capability integration.
- Reliable enforcement of installation-local mute/mode policy before an OS directly displays a remote alert push.
- Native decoding of currently inconsistent APNs metadata and unverified generic-notification payloads.
- Live push-provider registration/delivery, token-rotation, and backend interoperability verification.

## Voice feature — Android client connected

Implemented:

- Shared `feature/voice` domain and data layers: typed `VoiceRepository.joinChannel`
  returning LiveKit credentials, deployment-keyed secure-session access, node
  discovery from the root configuration, `POST /channels/{id}/join_call` with
  `force_disconnect`, and `wss://` server URL normalization.
- Voice-channel detection honoring both backend shapes: `channel_type` of
  `VoiceChannel` and `TextChannel` channels carrying `voice` information.
- Android `VoiceSessionController` owning the LiveKit room (connect, mic
  publish, auto-reconnect state, deafen via remote-track volume, participant
  counts) plus a `VoiceViewModel` orchestrating credential fetch and join.
- Voice channel tap flow in the home shell with point-of-use `RECORD_AUDIO`
  requests, rationale dialog, and permanent-denial routing to system settings.
- Voice dock card above the bottom navigation (channel, connection state,
  mute, deafen, disconnect) and live participant names under voice channels
  in the channels sheet, fed by gateway voice state.
- One-shot `POST_NOTIFICATIONS` request on home load.
- Deterministic DTO, Ktor, mapper, and repository tests; live emulator smoke
  test covering prompt, connect, participant listing, and disconnect.

Deferred outside the current voice scope:

- Camera and screen share (MediaProjection foreground service and manifest
  entries), soundboard playback into the room, and the shared music queue.
- Foreground-service-backed microphone so calls survive app backgrounding.
- iOS LiveKit adapters.

## Planned feature sequence

1. Camera/video state and native capture/rendering adapters.
2. Screen sharing, screen audio, viewer claims, and PiP.
3. Soundboard and synchronized music policy/protocol.
4. Platform update presentation and release channels.
5. Linux host evaluation after mobile behavior stabilizes.

## Acceptance gate for every feature

- One primary type per file unless a tightly scoped sealed hierarchy is clearer together.
- Domain types are independent of DTO and platform types.
- Public repository contracts expose product operations.
- External and persisted formats have dedicated DTOs and mappers.
- Deterministic common tests cover success, invalid data, failures, cancellation/generation behavior, and migrations.
- Android and iOS adapters have platform tests.
- Live interoperability is verified where mocks cannot prove protocol or media behavior.
