# Contributing to Stonks Chat KMP

Report reproducible bugs or propose larger changes in a GitHub issue. Include
the platform and app version, what you expected, and steps to reproduce with
sample data. Remove account details, tokens, and private deployment URLs from
logs and screenshots.

Keep shared domain and networking code in `shared`, Android UI in
`androidApp`, and iOS UI in `iosApp`. For a pull request, explain the change,
which platforms it affects, and how you verified it. Add deterministic tests
when shared behavior changes.

With the prerequisites in the [README](README.md), run:

```sh
./gradlew verifyCoreVersion :shared:linuxX64Test
./gradlew :androidApp:testDebugUnitTest :androidApp:assembleDebug
```

For iOS changes, use macOS and Xcode and run the relevant iOS simulator tests.
Submit work you have the right to contribute under the repository's
[Apache 2.0 license](LICENSE).
