# Contributing to WebClaw

Thanks for helping make WebClaw a useful window into the visual internet.

## Before opening a pull request

1. Check the [roadmap](docs/ROADMAP.md) and existing issues so work fits the current phase.
2. Keep the app native: Kotlin, Jetpack Compose, and Android APIs. Do not add a WebView-based product surface.
3. Respect the terms, rate limits, attribution requirements, and download rules of every provider.
4. Never commit API keys, signing credentials, personal data, downloaded media, or generated build output.
5. Add or update tests for behavior changes and update documentation when provider capabilities or limitations change.

## Local development

- Use JDK 17 and Android SDK Platform 36 (or the version configured in `app/build.gradle.kts`).
- Open the repository in a current Android Studio release, or run `./gradlew :app:assembleDebug :app:testDebugUnitTest` (the checked-in wrapper pins Gradle 8.13).
- Wikimedia Commons search does not require an API key. Other API providers are not enabled in this MVP.

## Pull requests

- Keep changes focused and describe user-visible behavior and testing performed.
- Do not label a provider as available until a real integration and error path exist.
- Include screenshots only when they represent a running build, not a mockup.

By contributing, you agree that your contributions are provided under the repository's Apache-2.0 license.
