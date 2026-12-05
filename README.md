# WebClaw

**A native window into the visual internet.** WebClaw is an early Android MVP for discovering and organizing public visual media from independent catalogs. It is built with Kotlin and Jetpack Compose—not a website or WebView wrapper.

> **Project status: foundation + first provider.** Wikimedia Commons search, discovery, local bookmarks/collections, browsing history, and a native media viewer are implemented. Other providers, downloads, and advanced discovery are not yet implemented. See the [roadmap](docs/ROADMAP.md) and [provider status](docs/PROVIDERS.md).

## Screenshots

<!-- Add verified device/emulator captures here after a build is available. -->

## What works today

- Six native destinations: Discover, Search, Explore, Collections, Library, and Settings.
- A dark-first Material 3 design system, the supplied black-and-white globe-and-pins WebClaw icon in the launcher and app header, light/dark/system themes, and persisted grid density.
- **Real Wikimedia Commons content** through its public MediaWiki Action API. Search, discovery, relevance/recent/random sorting, provider pagination, thumbnails, file metadata, source URLs, and available author/license attribution are mapped into a provider-neutral model.
- Media type filters use Commons search operators. Topic cards in Explore launch live searches; they are not trending or personalized recommendations.
- Coil image/GIF rendering, pinch/double-tap image zoom, and Media3 playback for direct video formats that the device can decode. Unsupported files have an original-source route.
- Source attribution, original page/file links, native link sharing, and URL copying.
- Room-backed saved online references, collections, favorites, recent views, and recent searches. Bookmarks keep references and metadata; they do not download the original media.
- DataStore-backed appearance preferences and local history-clear controls.
- A provider contract and concurrent registry that isolates source failures and keeps continuation tokens per provider.

## Not implemented yet

- Internet Archive, Openverse, Unsplash, Pixabay, YouTube, GIPHY, Tenor, and NASA integrations.
- API credential management for third-party providers. **The current Wikimedia integration requires no API key.**
- Authorized downloads/download management, reverse image search, recommendations/personalization, and a YouTube player integration.
- Dedicated full-screen/picture-in-picture video behavior, animated playback controls for GIFs, and complete offline media caching.
- Instrumented Room/UI tests and a release-signing pipeline.

These limitations are intentional and are not represented as completed features. For provider requirements, see [docs/PROVIDERS.md](docs/PROVIDERS.md).

## Technology

| Area | Implementation |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| App structure | MVVM, provider-neutral domain contracts, Hilt dependency injection |
| Navigation | Navigation Compose |
| Networking | Retrofit, OkHttp, Kotlin serialization |
| Media | Coil 3 (images/GIFs), AndroidX Media3 (compatible direct video sources) |
| Persistence | Room for local library/history, Preferences DataStore for settings |
| Background work | WorkManager dependency is available for a future download phase; no download worker is shipped yet |
| Build | Gradle Kotlin DSL, centralized version catalog, Android Gradle Plugin 8.13.0, Kotlin 2.2.20 |

The app targets Android API 36, supports API 26 and newer, and compiles with JDK 17.

## Architecture

```text
Compose screens + Navigation
           ↓
       ViewModels
           ↓
  MediaRepository (domain contract)
     ├─ MediaProviderRegistry → WikimediaProvider → Retrofit / OkHttp
     └─ Room DAOs → bookmarks, collections, viewed/search history

 UserPreferencesRepository → Preferences DataStore
```

Provider DTOs and mapping live under `data/provider`; UI code consumes a single `MediaItem` model. The provider registry runs independent requests under a supervisor scope so a single source failure cannot cancel successful sources. More detail is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Provider and attribution

Wikimedia Commons is the only active provider. Public search needs no account or API key. The app sends a descriptive User-Agent and uses HTTPS. File reuse terms are **per item**, not uniform: check the Commons source page and the supplied license/attribution metadata before reuse or download. WebClaw does not extract protected streams or bypass access controls.

## Getting started

### Requirements

- JDK 17.
- Android SDK Platform 36 and Android build tools supported by the installed Android Gradle Plugin.
- Network access to Google Maven and Maven Central for dependency resolution, and Wikimedia Commons for live media search.

The checked-in Gradle wrapper downloads Gradle 8.13 and verifies the distribution against its SHA-256 checksum. This coding sandbox has no JDK or Android SDK, so builds cannot run locally here. The hosted [Android CI run for commit `636ef0c`](https://github.com/thehardysaint/webclaw-build/actions/runs/47554961261) passed: debug and minified release APK builds completed, all six JVM unit tests passed, and the debug APK plus test reports were uploaded.

### Build and test

From the repository root, with JDK 17 and Android SDK Platform 36 configured (the wrapper downloads Gradle 8.13):

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:testDebugUnitTest
```

Or open this repository in Android Studio and run the `app` configuration. Android Studio will create/use a local SDK configuration; do not commit `local.properties`.

The debug APK output is `app/build/outputs/apk/debug/app-debug.apk`.

### API credentials

No credentials are required for the current Wikimedia Commons provider. Other providers are not wired in. When added, local keys must be supplied via an untracked local configuration file and production secrets via protected CI/backend configuration—never hardcoded in source or committed to Git. See [docs/PROVIDERS.md](docs/PROVIDERS.md).

## Tests

Unit tests currently cover Commons result mapping, safe HTTPS media URLs, provider failure isolation, and provider-specific pagination-token aggregation:

```bash
./gradlew :app:testDebugUnitTest
```

All six current JVM unit tests pass in the hosted CI run linked above. Room instrumentation tests, ViewModel tests, and Compose UI tests are still planned.

## GitHub Actions

`.github/workflows/android-ci.yml` checks out the code, configures JDK 17 and Gradle 8.13, builds both debug and minified release variants, runs `:app:testDebugUnitTest`, and uploads the installable debug APK plus unit test reports. Pushing a `v*` tag also runs `.github/workflows/release-preview.yml`: it tests the app, builds debug and minified release variants, and publishes an installable debug-signed APK as a GitHub prerelease. The [v0.1.0 preview APK](https://github.com/thehardysaint/webclaw-build/releases/tag/v0.1.0) was published after the [tagged build and test run](https://github.com/thehardysaint/webclaw-build/actions/runs/47555681385) passed. This is for sideloaded previews only—not Google Play or a production release. The signing key is ephemeral, so subsequent preview APKs may require uninstalling the previous build. A stable, protected production signing configuration remains a release-readiness task.

## Development

- [Roadmap](docs/ROADMAP.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Provider status and credential notes](docs/PROVIDERS.md)
- [Contribution guide](CONTRIBUTING.md)
- [Changelog](CHANGELOG.md)

## Privacy

WebClaw has no account, analytics, or remote recommendation service in this MVP. Saved references, collections, recent searches, and viewed items are stored locally. Search requests are sent to Wikimedia Commons so it can return matching public catalog items. Clear local browsing/search history in Settings.

## License and credits

The repository includes an Apache License 2.0 `LICENSE`. WebClaw is developed by [thehardysaint](https://github.com/thehardysaint). Media remains owned/licensed by its respective creators and source providers; attribution information is shown when available.
