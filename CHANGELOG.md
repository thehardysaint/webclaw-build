# Changelog

All notable changes to **WebClaw** will be documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.1] - 2026-12-06

### Fixed
- **Image & thumbnail previews not loading across Wikimedia Commons, Openverse, NASA, and Internet Archive**:
  - Updated Wikimedia Commons requests & normalization to comply with Wikimedia's standard `$wgThumbnailSteps` ladder (`500px` grid thumbs, `1280px` previews; snapping legacy non-standard widths such as `600px`/`640px`/`800px` cleanly, supporting `thumb.wikimedia.org`, stripping `?utm_source=`, and requesting `thumbmime`).
  - Split OkHttp into three qualified clients (`@ApiHttpClient` with `Accept: application/json`, `@MediaHttpClient` with `Accept: image/*, */*;q=0.5`, and `@StreamHttpClient` with `Accept: */*`), eliminating HTTP `406 Not Acceptable` errors from Openverse's thumbnail proxy and image CDNs.
  - Bypassed Openverse's slow/failing `/thumb/` proxy for Wikimedia Commons entries by building direct standard-step Wikimedia thumbnail URLs (`500px` / `1280px`) with automatic upstream fallback.
  - Added `HttpsRedirectInterceptor` to upgrade `http://` redirect targets to `https://` while preserving strict HTTPS-only `network_security_config.xml` (fixing `CLEARTEXT communication not permitted` failures on archive/CDN redirects).
  - Added `TransientRetryInterceptor` with bounded exponential backoff (`Retry-After` aware) for transient `429` / `502` / `503` / `504` responses on `GET`/`HEAD` requests.
  - Fixed `UrlValidator` percent-encoding of spaces, brackets, and non-ASCII characters in NASA, Internet Archive, and Wikimedia URLs without double-encoding existing `%XX` escapes.
  - Hardened Coil 3 `SingletonImageLoader` with explicit fetcher/decoder registration (`serviceLoaderEnabled(false)`), `ConnectivityChecker.ONLINE` (avoiding OEM/VPN false-offline rejections), 24% memory cache, 150 MB disk cache, and Coil 3 / `MediaDownloadWorker` R8 ProGuard keep rules.
- **Video preview & playback reliability**:
  - Switched `PlayerView` to an XML-inflated `TextureView` (`app:surface_type="texture_view"`), fixing `SurfaceView` black-screen and flicker glitches inside Compose `HorizontalPager`.
  - Displayed crisp video poster thumbnails seamlessly until ExoPlayer invokes `onRenderedFirstFrame()`.
  - Fixed initial "no playable stream" flash in `MediaViewerViewModel` by pre-populating `resolvingIds` synchronously for unresolved video items, plus added inline retry on resolution/playback failure.
  - Routed Wikimedia Ogg Theora (`.ogv` / `video/ogg`) clips to `EXTERNAL_ONLY` (not natively decoded by Android Media3), preferred clean non-`.ia.` H.264/MPEG4 streams + poster thumbnails for Internet Archive, and made NASA video/poster matching safe against query strings and spaces.
- **Stability & state synchronization**:
  - Fixed `ExploreViewModel.loadSpotlights()` finishing `isRefreshing` prematurely before concurrent spotlight searches completed (now uses cancellable `Job` + `supervisorScope` + `awaitAll()`).
  - Increased per-provider timeout to `15s` and details resolution timeout to `18s` to accommodate slower public archive responses.
  - Made `DiscoverViewModel` reactively reload when enabled providers change in Settings.

### Changed & Improved
- **Reusable `WebClawMediaImage` component**: Replaced heavy `SubcomposeAsyncImage` / single-URL `AsyncImage` call sites across 9 screens with lightweight remembered `ImageRequest`s, ordered multi-URL fallback chains (`imageCandidateUrls` / `viewerImageCandidateUrls`), shimmer skeletons respecting reduced-motion preference, and inline tap-to-retry pills.
- **In-app video player**: Added `-10s` / `+10s` skip buttons, active speed chip badge (`1.5×`), Picture-in-Picture (PiP) mode control with `LocalInPictureInPicture` auto-hidden chrome, and refined glassy transport bar.
- **UI polish**: Refined `MediaCard` (`16dp` corners, hairline borders, contrast scrims, spring-animated bookmark pill, frosted play button, provider accent dots, `4K`/`HD+` tags), added contextual icons to `MediaTypeFilterRow` chips, animated bottom navigation selection pills, floating "Back to top" button in `MediaStaggeredGrid`, and slim filter-switch loading bar + auto-scroll-to-top on `DiscoverScreen`.
- **CI & tests**: Added `MediaPreviewPipelineTest` covering URL encoding, Wikimedia step snapping, Openverse/NASA/Archive/Wikimedia mappers, candidate URLs, and network interceptors; expanded CI to verify `compileDebugAndroidTestKotlin`, `assembleRelease` (R8), and inline failure annotations. Made `release.yml` release creation idempotent.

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
