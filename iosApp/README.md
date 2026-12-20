# Stonks Chat for iOS

The app targets **iOS 26** and uses SwiftUI’s native Liquid Glass tab bar, navigation bars, and controls. It follows Android’s Messages → conversation, Servers → channels → conversation, and You → settings flow. Each tab owns a separate navigation stack. SwiftUI handles UI state and lifecycle; `StonksShared` handles deployment discovery, authentication, gateway events, and messaging. Sessions are stored in the Keychain per deployment.

The initial client covers official and custom HTTPS servers, authentication and session restore, friends and existing DMs, server text channels, message history and text sending, profile summary, appearance, and sign-out. Voice, media/attachment sending and playback, push notifications, admin screens, and CAPTCHA completion are not implemented on iOS. A friend without an existing one-to-one DM is listed but cannot start a new DM from this client.

## Build

On an Apple silicon Mac with **Xcode 26**, its iOS 26 simulator runtime, and JDK 17:

```bash
brew install xcodegen
cd iosApp
xcodegen generate
open Stonks.xcodeproj
```

Select the **Stonks** scheme and an iOS 26 simulator, or build it without signing:

```bash
xcodebuild -project Stonks.xcodeproj -scheme Stonks -configuration Debug \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

Xcode's pre-build phase calls Gradle to produce `StonksShared`. A physical device needs an Apple development team and signing. Don’t commit the generated Xcode project. CI builds the SwiftUI target in addition to running shared iOS tests.

## Simulator check

Choose a server, sign in, open an existing conversation, send a test message, and confirm it appears on another client. Switch between Messages, Servers, and You and verify the tab stacks retain their routes. Relaunch to check Keychain session restoration, then sign out and verify that the app returns to authentication.
