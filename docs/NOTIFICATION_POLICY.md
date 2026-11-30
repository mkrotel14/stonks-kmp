# Notification policy

## Shared ownership

The shared notification feature evaluates foreground gateway-created messages, creates platform-neutral presentation intents, prevents recent duplicate delivery, and manages the current authenticated session's backend push subscription.

Android, Apple, and desktop hosts own notification permission prompts, OS channels/categories, APNs/FCM token acquisition, native presentation, sound playback, click handling, and deep-link navigation.

## Foreground candidate source

`NotificationCoordinator` consumes only `GatewayRepository.messagingEvents` entries of `MessagingGatewayMutation.Created`. It does not consume the lossy generic `GatewayEvent.MessageCreated` stream, message updates, reactions, deletes, history pages, or ready-snapshot messages.

The coordinator does not start or stop the gateway. The host starts notification coordination before or with its gateway lifecycle and supplies a `NotificationPresenter` implementation.

## Evaluation precedence

A candidate is suppressed in this order:

1. Desktop/local notifications are disabled.
2. The current user authored the message.
3. The channel is absent from the current gateway snapshot.
4. The permission engine cannot establish `ViewChannel`.
5. The message carries the authoritative suppress-notifications flag.
6. The message is a `CallStarted` system event.
7. The channel has an indefinite mute or a timed mute whose timestamp is greater than the evaluation time.
8. The effective channel mode is `NONE`.
9. The effective mode is `MENTION` and the current user is not mentioned.
10. A previously claimed recent-delivery receipt identifies the candidate as a duplicate.

A mute expires exactly when its timestamp equals the evaluation time. Expired persisted mute records do not suppress and need not be immediately deleted.

## Notification modes

An explicit per-channel mode takes precedence over the global `mentionsOnly` preference:

- `ALL`: permits ordinary messages and bypasses only global mentions-only behavior.
- `MENTION`: requires a recognized mention.
- `NONE`: suppresses every message in the channel.

Without an explicit mode, global `mentionsOnly` selects `MENTION`; otherwise the default is `ALL`.

Direct and group messages are not implicitly mentions.

## Mention recognition

A message mentions the current user when one of these applies:

- `mentionedUserIds` contains the current user ID.
- In a server channel, `mentionedRoleIds` intersects the current member's roles.
- In a server channel, visible message text contains `@everyone` or `@online`.

Closed inline/fenced code spans and escaped mention tokens are ignored. Direct/group channels do not interpret textual mass mentions.

## Presentation

Sender precedence is masquerade, webhook, useful mapped author metadata, gateway snapshot user metadata, then `Someone`.

Server titles use `<server> · #<channel>`. Non-server titles use the sender. Bodies use trimmed content with known user/role mention display names, `Sent an attachment` when content is absent but attachments exist, or `New activity` otherwise.

When notification content is hidden, only the body is replaced with `New notification`; server/channel or sender identity remains in the title, matching the verified client behavior.

Titles and bodies are capped at 120 and 500 Unicode scalar values respectively. The shared intent requests either the single message cue or no sound. Mention, direct-message, and server-message settings determine whether that same cue is enabled; the master sound setting gates every category.

There is intentionally no foreground-window or currently-open-channel suppression because the verified desktop behavior does not apply one.

## Deduplication

Recent delivery receipts are isolated by deployment API URL and user ID, then keyed by message ID. Claims are serialized across factory-created stores in the process. Each scope retains the newest 1,000 claims and evicts oldest entries deterministically.

This is a bounded duplicate-delivery window, not an eternal receipt ledger. It coordinates duplicate gateway/native candidates that reach application code, but cannot prevent an OS from displaying an alert before the application evaluates it.

Corrupt or future receipt schemas fail closed with `STORAGE_FAILURE`. Explicit `clear` removes the scoped key without decoding it and can recover corrupt storage.

## Push subscriptions

The shared repository implements only the verified backend operations:

- `POST /push/subscribe`
- `POST /push/unsubscribe`

APNs maps to `endpoint = "apn"`, an empty structural `p256dh`, and the device token in `auth`. FCM uses `endpoint = "fcm"` with the registration token in `auth`. Web Push supplies its HTTPS endpoint, P-256 key, and auth secret.

One subscription belongs to the current authenticated session and a subscribe operation replaces it. There is no fetch-status, list, test, receipt, per-field update, or multi-subscription endpoint.

A definitive HTTP 401 removes the rejected secure session credential. HTTP 403 preserves it as a permission denial. Push tokens and key material use redacted domain and transport representations.

## Background delivery boundary

The backend does not evaluate installation-local channel modes or mutes. Native hosts must register push tokens and decide how data/silent pushes are transformed into local notifications where platform policy permits. OS-displayed alert pushes may appear before shared policy executes.

Backend APNs custom metadata currently has source-level field-name defects, and generic notifications are not verified end to end. The shared feature therefore does not invent decoders for those payloads. Message, friend-request, call, badge, generic, and click-action native payload handling remains a platform/live-interoperability task.
