# Stonks Kotlin Multiplatform

Stonks mobile clients share an idiomatic Kotlin Multiplatform domain and data library while retaining native presentation layers:

```text
shared                   androidApp              iosApp
Kotlin Multiplatform     Jetpack Compose         SwiftUI
Domain + data logic      Android presentation    iOS presentation
Ktor repositories        Android integrations    Apple integrations
```

The existing desktop application is a behavioral reference for product parity. Its Rust, TypeScript, Solid, IPC, and desktop-shell architecture is not reproduced in this repository.

Android is the active development target. The iOS client is an early scaffold
and currently has a known Keychain interop build failure.

## Shared architecture

The publishable `:shared` module is organized by feature and layer:

```text
shared/src/commonMain/kotlin/com/rdxlabs/stonks
├── core
│   ├── error
│   ├── network
│   ├── persistence
│   └── version
└── feature
    ├── deployment
    │   ├── domain
    │   │   ├── model
    │   │   ├── repository
    │   │   └── usecase
    │   └── data
    │       ├── dto
    │       ├── mapper
    │       ├── repository
    │       └── source
    ├── compatibility
    │   └── domain
    ├── settings
    │   ├── account
    │   ├── preferences
    │   ├── privacy
    │   ├── profile
    │   ├── session
    │   └── sync
    └── notification
        ├── coordination
        ├── data
        └── domain
```

Domain packages contain platform-independent business models, repository contracts, and use cases. Data packages contain Ktor, serialization, persistence, DTO, and mapping details. Android and Apple framework types do not enter shared APIs.

Public API declarations are checked with Kotlin explicit API mode. Important primary types have dedicated files, and tests mirror production package structure.

## Versions

- `stonksCoreVersion` versions the published shared library.
- `stonksAndroidVersionName` and `stonksAndroidVersionCode` version the Android application.
- Xcode owns iOS marketing and build versions.

`./gradlew verifyCoreVersion` ensures the Gradle artifact version matches `SharedLibrary.VERSION`.

## Linux/common validation

```bash
mise install
mise exec -- ./gradlew verifyCoreVersion :shared:linuxX64Test
```

The Linux target provides fast validation of common Kotlin. It does not by itself integrate the library into the existing Rust desktop application.

## Android validation

```bash
mise exec -- ./gradlew :androidApp:testDebugUnitTest :androidApp:assembleDebug
```

The debug APK is written to `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.

## iOS validation

On macOS:

```bash
brew install xcodegen
cd iosApp
xcodegen generate
open Stonks.xcodeproj
```

Xcode builds and embeds the `StonksShared` framework. SwiftUI owns navigation, lifecycle, presentation state, and Apple platform capabilities.

## Documentation

- `docs/FEATURE_BOUNDARIES.md` defines shared versus platform ownership.
- `docs/ROADMAP.md` tracks feature implementation order and acceptance gates.
- `docs/UPDATE_STRATEGY.md` explains shared-library versioning and why mobile code updates require signed application releases.

## Contributing and distribution

See [CONTRIBUTING.md](CONTRIBUTING.md) for development contributions and
[Distribution](docs/DISTRIBUTION.md) for signing and release options.
See [Security](SECURITY.md) for private vulnerability reporting.
Project-authored code is licensed under [Apache 2.0](LICENSE).
See [NOTICE](NOTICE) for third-party material.
