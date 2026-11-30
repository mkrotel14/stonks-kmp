# Shared-core versioning and update strategy

## Native code is part of the application

KMP does not create a replaceable cross-platform bytecode bundle:

- Android compiles Kotlin into DEX/native libraries inside the signed APK or AAB.
- iOS compiles the KMP framework into native machine code embedded in the signed application.
- Linux may consume JVM bytecode or a Kotlin/Native library, depending on the eventual host.

Therefore, a new `stonks-core` implementation normally requires a new signed application release. This is mandatory on iOS: applications cannot download and execute replacement frameworks to bypass App Store review. Downloaded DEX/JAR execution is also unsuitable for a normal Play-distributed Android app.

## Version the contract independently

Use semantic versions for `stonksCoreVersion`:

- Patch: implementation fix without a public API change.
- Minor: backward-compatible API or serialized-field addition.
- Major: incompatible public API, serialization, or behavior change.

Every host records both versions in diagnostics:

```text
appVersion=0.1.0
coreVersion=1.0.0
contractMajor=1
```

An app upgrade changes its pinned Maven/XCFramework dependency and ships through the normal platform channel.

## Safe OTA data

The backend may update signed or authenticated declarative data interpreted by code already in the app:

- Feature flags from a closed, locally defined key set
- Deployment discovery and service endpoints
- Minimum supported app/core versions
- Theme tokens under a strict schema
- Server capabilities
- Content and localization data
- Protocol compatibility notices

A suggested compatibility response is:

```json
{
  "minimumAppVersions": {
    "android": "0.1.0",
    "ios": "0.1.0",
    "linux": "3.2.2"
  },
  "minimumCoreMajor": 1,
  "recommendedCoreVersion": "1.1.0",
  "features": {
    "messageSearch": true
  }
}
```

The installed client may warn, disable an unsupported feature, or require a store update. It must reject unknown executable instructions.

## Do not implement

- Downloaded DEX, JAR, `.framework`, `.dylib`, or `.so` execution
- A general JavaScript/Lua interpreter used to replace application behavior
- Server-supplied Compose or SwiftUI code
- Self-replacing iOS binaries
- An updater designed to bypass Play/App Store review

## Platform release paths

- Android: signed APK for direct distribution, or Play Store/AAB and Play in-app updates.
- iOS: App Store or TestFlight updates signed through Apple.
- Linux: signed distro packages or application artifacts; the future Linux host chooses its updater.

CodePush-style OTA is appropriate only for frameworks whose reviewed application intentionally embeds such an interpreter and where store policy permits the specific use. It is not a mechanism for replacing a compiled KMP native framework.
