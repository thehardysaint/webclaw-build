# Changelog

All notable changes to **WebClaw** will be documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.2] - 2026-12-06

### Added
- **5th zero-key live provider: Cleveland Museum of Art Open Access (`CLEVELAND_ART`)**: Single-request CC0 1.0 public-domain paintings, drawings, prints, and museum photography from `openaccess-api.clevelandart.org` with direct CDN images (`openaccess-cdn.clevelandart.org`, ~900px web preview + ~3400px JPEG print resolution) and strict per-item `share_license_status == "CC0"` verification.
- **Resumable HTTP `Range` downloads (`MediaDownloadWorker`)**: Stages bytes to a `.part` file in cache so canceled/interrupted downloads resume seamlessly via `Range: bytes=<offset>-` (`206 Partial Content`), recovers cleanly from `416 Range Not Satisfiable`, performs a free-space headroom check, atomically commits completed files into `MediaStore`, and cleans up `.part` files on delete.
- **On-device color palette extraction (`ColorPaletteExtractor` + `VisualSearchScreen`)**: Extracts up to 5 dominant quantized color swatches (with hex codes & human-readable labels) from picked device images off the main thread; tapping any swatch adds its color tone to related in-app search keywords.
- **Provider health-check upgrades (`ProvidersScreen`)**: Added a one-tap **Test all** top bar action and per-provider response latency readout (`ms`) alongside provider accent dots.
- **Live cache usage readout (`SettingsScreen` / `SettingsViewModel`)**: Displays actual Coil 3 disk + OkHttp cache size (and updates immediately after clearing).
- **Dismissible active-filter chips (`SearchScreen`)**: Shows inline `InputChip` pills for active sort, orientation, resolution, aspect ratio, date range, and provider filters with one-tap removal and `Reset`.
- **Viewer & player gestures**:
  - Vertical swipe-down-to-dismiss in `MediaViewerScreen` (when not zoomed) with progressive scale and dim transition.
  - Adjacent-page Coil 3 image prefetching (automatically skipped in `Data saver` mode).
  - Double-tap left/right to seek `-10s` / `+10s` (with animated overlay indicator & haptics) and double-tap center to play/pause in `InAppVideoPlayer`.
  - Loop toggle (`RepeatOne` / `RepeatOff`) with centered replay button when playback ends.
  - Tactile haptic feedback on Like, Save, Download, and double-tap seek.
- **Navigation polish**: Smooth reduced-motion-aware fade transitions in `NavHost`, and tapping the already-selected **Discover** tab smoothly scrolls back to the top.
- **Expanded tests**: Added `ClevelandArtAndFeaturesTest` (6 tests covering mapper CC0 enforcement, `MockWebServer` pagination & `429` handling, color palette extraction, `PlaybackQuality` candidate ordering, saved/history video `detailsResolved` bug regression, and `Content-Range` parsing).

### Fixed
- **Bookmarked & history video stream resolution bug (`Entities.kt`)**: `SavedMediaEntity.toDomain()` and `ViewHistoryEntity.toMediaItem()` previously set `detailsResolved = true` whenever `fullUrl` (the poster JPG) was non-null, preventing bookmarked NASA/Internet Archive videos from fetching their MP4 `streamUrl` when reopened. In-app videos now require a non-blank `streamUrl` to be considered resolved.
- **Persist resolved details back to `saved_media` (`MediaDiscoveryRepositoryImpl`)**: Freshly fetched stream URLs, dimensions, and durations are written back to existing `saved_media` rows while preserving bookmark/favorite flags and timestamps.
- **Wired previously unused settings end-to-end**: `PlaybackQuality` (`AUTO` / `HIGH` / `DATA_SAVER`) now drives `viewerImageCandidateUrls()`, neighbor prefetching, and `ExoPlayerFactory` `DefaultTrackSelector` resolution/bitrate & buffer limits; `autoplayVideoPreviews` (now defaulting to `true`) controls viewer video autoplay.
- Replaced `android.net.Uri.parse()` with `androidx.core.net.toUri()` in `DownloadScheduler` and surfaced Android Lint warnings as CI annotations.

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
