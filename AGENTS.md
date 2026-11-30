# Stonks KMP development rules

## Local build environment (this machine)

Always build and test with this setup:

- Android SDK and JDK are managed by mise and activated globally:
  `android-sdk@23.0`, `java@temurin-17.0.20+101`.
- Export `ANDROID_HOME="$HOME/.local/share/mise/installs/android-sdk/23.0"`
  before Gradle commands (the SDK also contains `ndk/29.0.14206865`).
- KVM is enabled (`/dev/kvm`); the debug AVD is named `stonks`
  (Pixel 6 profile, Android 36, `hw.keyboard=yes` so the host keyboard types
  into the emulator).
- Boot the emulator with
  `"$ANDROID_HOME/emulator/emulator" -avd stonks &` and confirm with
  `adb devices` (`emulator-5554`).
- Build and install with `./gradlew :androidApp:installDebug`, then launch
  `adb shell monkey -p com.rdxlabs.stonks -c android.intent.category.LAUNCHER 1`.
- Verify visual changes with `adb exec-out screencap -p > /tmp/shot.png`.

## Rules

- Android is the active platform target; iOS work is deferred.
- Install Android agent skills separately from [Android Skills](https://github.com/android/skills) if your tools support them. Read the matching installed skill before Android UI work.
- Keep the publishable `shared` KMP module free of UI and platform SDK types. Compose code belongs in `androidApp`; SwiftUI code belongs in `iosApp`.
- Organize shared features into `domain` and `data` layers. Domain contains models, repository interfaces, and focused use cases. Data contains DTOs, mappers, data sources, and repository implementations.
- Give important primary types dedicated files. Keep tests in packages mirroring production code.
- Use product-oriented Kotlin names and APIs. The desktop client is a behavioral reference only; do not reproduce Rust, TypeScript, Solid, Tauri IPC, or transport-command architecture.
- Keep public API explicit. Do not expose Ktor, serialization DTOs, persistence formats, Android types, Apple types, or media SDK types from domain APIs.
- Secrets must be supplied by deployment-keyed platform secure-storage implementations; never persist tokens in ordinary preferences or logs.
- Namespace `viewModel(key = ...)` keys per screen (e.g. `auth-…`, `home-…`). Every screen shares the activity-scoped ViewModelStore, and identical keys backed by different ViewModel classes evict each other, which recreates the ViewModels and resets in-memory UI state (this once flipped auth back to RESTORING and reset navigation on preference changes).
- Bump `stonksCoreVersion` and `SharedLibrary.VERSION` together. Run `./gradlew verifyCoreVersion`.
- Add deterministic `commonTest` coverage for domain behavior, validation, DTO mapping, repositories, persistence migrations, and serialization.
- Do not claim or implement arbitrary executable OTA updates. Follow `docs/UPDATE_STRATEGY.md`.
- Validate Linux/common targets locally. Validate Android with an installed SDK. Validate iOS only on macOS/Xcode.
