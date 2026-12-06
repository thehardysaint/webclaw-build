# Changelog

All notable changes to **WebClaw** will be documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.0] - 2026-12-06

### Added
- Native Android application scaffold (`com.hardysaint.webclaw`, Kotlin `2.2.21`, Jetpack Compose BOM `2026.06.01`, Material 3, Hilt, Room, DataStore, WorkManager, Media3, Coil 3).
- WebClaw dark-first visual identity, custom adaptive vector launcher icon (with monochrome themed icon), splash screen, and Dark / Light / Follow-system theme switching.
- Adaptive edge-to-edge navigation across all 6 main destinations: **Discover**, **Search**, **Explore**, **Collections**, **Library**, and **Settings**.
- Modular `MediaProvider` + `ProviderRegistry` architecture with concurrent provider queries, per-provider timeouts, error classification, and partial failure isolation.
- **Zero-key live providers**: Wikimedia Commons, NASA Image and Video Library, Internet Archive, and Openverse.
- **API-key-ready providers** (configured via untracked `local.properties` or environment variables): Unsplash, Pixabay, GIPHY, and YouTube Data API v3 (external-only playback compliant with YouTube Terms).
- Universal full-screen media viewer supporting swipe paging, pinch/double-tap zoomable images, pause/resume/replay GIFs, SVG decoding, and AndroidX Media3 ExoPlayer video playback.
- Dedicated Media Details screen displaying strictly source-supplied metadata, license/attribution cards, clickable tags, native share/copy/open actions, and "Find similar" search.
- Image-Based Discovery screen supporting device image selection, HTTPS URL preview, orientation extraction, related in-app search, and explicit external reverse-image links.
- Room-backed Collections, online Bookmarks, Favorites, and local Browsing History (with individual & bulk clear controls).
- WorkManager + MediaStore background Download Manager with notifications, progress bars, cancel, retry, duplicate detection, and download-permission enforcement.
- Comprehensive Settings screen & Provider Manager with live connection testing.
- JVM unit test suite (`CoreUtilsTest`, `ProviderMappersTest`, `WikimediaProviderNetworkTest`, `RepositoryAndUseCasesTest`, `ViewModelsTest`) and Room instrumented test (`WebClawDatabaseTest`).
- GitHub Actions CI (`ci.yml`) and Release (`release.yml`) workflows.
- Repository documentation: `README.md`, `ROADMAP.md`, `CHANGELOG.md`, `CONTRIBUTING.md`, `local.properties.example`.
