# iOS SwiftUI host

This directory is intentionally a SwiftUI application, not a Compose module.

On macOS:

```bash
brew install xcodegen
xcodegen generate
open Stonks.xcodeproj
```

Xcode owns signing, entitlements, app versions, and Apple platform capabilities. The generated project invokes Gradle to embed `StonksShared`; do not commit generated Xcode project files. SwiftUI owns presentation and platform lifecycle while consuming Kotlin domain and data APIs from the shared framework.
