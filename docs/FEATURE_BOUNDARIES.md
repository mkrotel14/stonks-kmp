# Feature boundaries

The shared Kotlin library owns reusable product behavior. Android Compose and iOS SwiftUI own presentation and operating-system integration.

| Feature | Shared Kotlin | Android | iOS |
|---|---|---|---|
| Deployment | Address policy, typed discovery, endpoint validation, repository, persistence serialization | DataStore adapter, network security policy, Compose screens | UserDefaults adapter, ATS policy, SwiftUI screens |
| Authentication | DTOs, validation, session use cases, MFA/onboarding state, deployment-keyed session contract | Keystore storage, CAPTCHA host, Compose presentation | Keychain storage, CAPTCHA host, SwiftUI presentation |
| Gateway | Protocol decoding, reconnect policy, normalized state reducers, generation ownership | Connectivity/lifecycle adapter | Network/lifecycle adapter |
| Communities | Permissions, roles, channels, categories, invites, moderation use cases | Native pickers and Compose UI | Native pickers and SwiftUI UI |
| Messaging | Timeline, pagination, optimistic mutations, drafts, mentions, reactions, search and cache policy | Android attachment/clipboard/share integrations | Apple picker/clipboard/share integrations |
| Settings | Versioned preferences, migrations, account/MFA, profile, sessions, blocked users, trusted domains, and synchronized settings | DataStore, native pickers, and Android system application | UserDefaults, native pickers, and Apple system application |
| Notifications | Foreground message policy, content/privacy formatting, bounded deduplication, gateway coordination, and push subscription HTTP contracts | Notification channels, permission flow, FCM token adapter, and presentation | UserNotifications, APNs token adapter, and presentation |
| Voice | Room/session orchestration, participant state, mute/deafen and gain policy | LiveKit Android, Android audio APIs | LiveKit Swift, AVAudioSession/AVFoundation |
| Video | Quality/publication/viewer policy | CameraX and Android renderers | AVFoundation and Apple renderers |
| Screen sharing | Publication state and viewer claim policy | MediaProjection and Android PiP | ReplayKit and Apple PiP |
| Soundboard/music | Catalog validation, queue reducer, synchronization protocol and host handoff | Android decode/mix/playback | Apple decode/mix/playback |
| Updates | Compatibility and release state | Play or signed APK update UX | App Store/TestFlight update UX |

## Layering rules

1. Domain models contain no serialization, HTTP, database, UI, or platform framework types.
2. Domain repository interfaces describe product capabilities, not generic transport commands.
3. Use cases express one business operation each.
4. Data DTOs represent external or persisted formats and never escape the data layer.
5. Mappers convert DTOs to validated domain models.
6. Repository implementations coordinate typed data sources and map failures to safe application errors.
7. Platform storage is supplied through narrow interfaces such as `KeyValueStore`; secrets use a separate secure-storage capability.
8. Android and iOS define their own ViewModels/presentation adapters and UI.
9. The desktop application may supply expected behavior and sanitized fixtures, but its implementation architecture and naming are not copied.
