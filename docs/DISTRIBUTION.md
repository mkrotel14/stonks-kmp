# Distribution

This repository contains the Android and iOS source. Follow the
[README](../README.md) to build locally.

## Android

Use a debug APK for development. For a release, build and sign an APK for
direct distribution or an Android App Bundle for Google Play. Configure your
own signing identity outside the repository and keep keystores and passwords
out of Git and CI logs.

## iOS

Generate the Xcode project, configure your own bundle identifier and signing
team, and distribute an archive through TestFlight or the App Store.

## Source and forks

The [Apache 2.0 license](../LICENSE) covers project-authored code. Keep
applicable copyright and attribution notices, include the license when
redistributing, and mark files you modify as required by the license.
See [NOTICE](../NOTICE) for bundled third-party material. Forks should use
their own signing identities and distinguish their builds from RDX Labs builds.
