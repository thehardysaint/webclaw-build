# WebClaw

**A window into the visual internet.**

WebClaw is a native Android visual media discovery platform built with Kotlin and Jetpack Compose. It aggregates publicly accessible photographs, illustrations, wallpapers, animated GIFs, SVGs, animations, historical archives, and open videos from multiple independent media catalogs inside one dark-first, edge-to-edge interface.

> WebClaw is a genuine native Android application — not a website or WebView wrapper. Bookmarks, collections, search history, and browsing history remain strictly local on your device with zero analytics or tracking SDKs.

---

## Main Features

- **Discover Feed** — Infinite-scrolling masonry (`LazyVerticalStaggeredGrid`) aggregating multiple independent media providers in parallel with round-robin interleaving, cross-provider deduplication, pull-to-refresh, media-type filters (`All`, `Images`, `Videos`, `GIFs`, `Animations`, `Illustrations`, `Wallpapers`, `Other`), sorting (`Relevance`, `Recent`, `Popular`, `Trending`, `Random`), loading skeletons, and non-fatal partial-provider error banners.
- **Universal Search** — Simultaneous multi-provider search with live local suggestions, recent search history, dismissible inline active-filter pills, and a filter bottom sheet (media type, provider selection, orientation, minimum resolution when supplied, aspect ratio, date range, and sorting).
- **Image-Based Discovery** — Select a local image or paste a public HTTPS image URL to inspect dimensions/orientation, extract an on-device dominant color palette (with tappable hex/color-name keyword chips), run related in-app provider searches, or launch explicit opt-in external reverse image lookups (Google Lens / TinEye) in your browser.
- **Explore** — Live spotlight carousels (`Featured & Popular`, `Space & Astronomy`, `Open Videos`), active source status strip, configurable category cards (with hide/restore controls), and randomized topic discovery.
- **Universal Media Viewer** — Full-screen immersive `HorizontalPager` with swipe navigation, swipe-down-to-dismiss (when unzoomed), neighbor image prefetching (respecting `Data saver`), and haptic feedback:
  - *Images / WebP / AVIF / SVG*: Pinch-to-zoom, double-tap zoom, clamped pan & drag, fit-to-screen reset, thumbnail-first loading, and quality-aware candidate URL fallback (`Auto` / `High` / `Data saver`).
  - *GIFs / Animated WebP*: Animated decoding via Coil 3 (`AnimatedImageDecoder` on API 28+, `GifDecoder` fallback) with pause, resume, and replay controls.
  - *Videos*: Lifecycle-aware **AndroidX Media3 ExoPlayer** (`TextureView` inside `HorizontalPager` for flicker-free paging) with poster-until-first-frame preview, custom HTTPS-upgrading OkHttp data source, play/pause, double-tap left/right & button `-10s`/`+10s` skip, loop toggle & replay, seek slider, duration/progress, playback speed (`0.5x`–`2.0x`), quality track/buffer profiles, aspect-ratio switching (`Fit` / `Zoom` / `Fill`), Picture-in-Picture mode, mute toggle, buffering indicator, and retry/external fallback.
  - *External-only & Unsupported Formats*: Respects platform rules (e.g., YouTube opens in the official app/browser with zero stream extraction; Ogg Theora `.ogv` routes cleanly to external view) and displays clear explanations for unsupported file types.
- **Media Details & Attribution** — Shows only metadata supplied by the original source (title, cleaned description, creator, provider, source domain, publication date, pixel dimensions, resolution tier, duration, MIME/format, file size, license, clickable license URL, copyable attribution, tappable tags, and original URL) plus "Find similar" search.
- **Collections & Local Library** — Clear distinction between **online bookmarks** (lightweight metadata + source URL in Room — never auto-downloaded) and **downloaded files** (stored offline via MediaStore / app storage). Supports create/rename/delete collections, cover thumbnails, favorites, search/sort inside collections, sharing collection link summaries, and local browsing history.
- **Download Manager** — Background WorkManager + OkHttp streaming downloads with staged `.part` **HTTP `Range` (`206 Partial Content`) resume** support, atomic Android `MediaStore` commits (`Pictures/WebClaw`, `Movies/WebClaw`, `Download/WebClaw`, or app-private storage), progress bars, notifications, cancel/pause, retry/resume, duplicate detection, free-space guard, and license/permission enforcement.
- **Personalization & Settings** — Persisted via DataStore: Dark / Light / Follow-system theme, adaptive grid density (`Comfortable`, `Compact`, `Spacious`), reduced motion mode, provider manager with individual & one-tap **Test all** latency checker, default sort, local media-type prioritization, GIF/video playback toggles & quality profiles, download folder, live cache size readout, and local history/cache management.
- **Adaptive Layouts** — Edge-to-edge UI supporting both compact phones (bottom navigation bar) and medium/expanded screens/tablets (`NavigationRail` and multi-column masonry grids).

---

## Screenshots

*No screenshots yet — real device/emulator screenshots will be added once verified builds are captured.*

---

## Supported Media Providers

Each provider implements the common `MediaProvider` interface managed by `ProviderRegistry`. Every provider runs inside an isolated coroutine with a timeout — if one provider fails, times out, or hits a rate limit, all other active providers continue returning results.

| Provider | Status Out of the Box | Media Types | Direct Download | In-App Video | API Key Needed |
| --- | --- | --- | --- | --- | --- |
| **Wikimedia Commons** | Active immediately | Images, Videos, GIFs, Animations, Illustrations/SVG, Wallpapers, Other | Yes (per-item license) | Yes (WebM/OGV/MP4) | No |
| **NASA Image & Video Library** | Active immediately | Images, Videos, Animations, Illustrations | Yes | Yes (MP4 via `/asset/{id}`) | No |
| **Internet Archive** | Active immediately | Images, Videos, GIFs, Animations, Illustrations, Other | Yes (per-item rights) | Yes (MP4/WebM via `/metadata/{id}`) | No |
| **Openverse** | Active immediately (anonymous rate limits) | Images, GIFs, Illustrations, Wallpapers | Yes | N/A | No |
| **Unsplash** | Client implemented, awaiting key | Images, Wallpapers | Yes (with attribution) | N/A | `UNSPLASH_ACCESS_KEY` |
| **Pixabay** | Client implemented, awaiting key | Images, Illustrations, Wallpapers, Videos, Animations | Yes | Yes (MP4) | `PIXABAY_API_KEY` |
| **GIPHY** | Client implemented, awaiting key | GIFs, Animations | Open original source | N/A | `GIPHY_API_KEY` |
| **YouTube** | Client implemented, awaiting key | Videos (metadata & thumbnails) | Open on YouTube | External only (YouTube Terms) | `YOUTUBE_API_KEY` |

---

## Technology Stack

| Component | Technology |
| --- | --- |
| Language | Kotlin `2.2.21` |
| UI Framework | Jetpack Compose (BOM `2026.06.01`) + Material 3 |
| Architecture | MVVM + Clean Architecture layers (`domain`, `data`, `ui`) |
| Async | Kotlin Coroutines `1.10.2` + StateFlow / SharedFlow |
| DI | Hilt `2.58` + KSP `2.2.21-2.0.5` |
| Networking | Retrofit `3.0.0` + OkHttp `4.12.0` + HTTPS-only network security config |
| Serialization | `kotlinx.serialization` JSON `1.9.0` |
| Image / GIF / SVG Loading | Coil 3 `3.4.0` (`coil-compose`, `coil-network-okhttp`, `coil-gif`, `coil-svg`, `coil-video`) |
| Video Playback | AndroidX Media3 ExoPlayer `1.9.4` + `media3-datasource-okhttp` |
| Local Database | Room `2.8.5` (with exported JSON schema) |
| Preferences | Jetpack DataStore Preferences `1.1.7` |
| Background Tasks | WorkManager `2.10.3` + `hilt-work` |
| Navigation | Navigation Compose `2.9.5` |
| Build System | Gradle `8.14.3` (Kotlin DSL + Version Catalog `gradle/libs.versions.toml`), AGP `8.13.2` |
| SDK Targets | `minSdk 26` · `compileSdk 36` · `targetSdk 36` · Package `com.hardysaint.webclaw` |

---

## Architecture Overview

```text
app/src/main/java/com/hardysaint/webclaw/
├── MainActivity.kt              # Edge-to-edge host, splash screen, dynamic system bars
├── WebClawApplication.kt        # Hilt entry, Coil 3 singleton ImageLoader, Hilt WorkManager config
├── core/util/                   # UrlValidator, WikimediaUrlHelper, ColorPaletteExtractor, HtmlCleaner, FormatUtils, MediaClassifier, RouteIdCodec, ExternalActions
├── domain/
│   ├── model/                   # Unified MediaItem, SearchFilters, ProviderInfo, Collections, Downloads, Preferences
│   ├── provider/                # MediaProvider & ProviderRegistry contracts
│   ├── repository/              # Repository interfaces
│   └── usecase/                 # DeduplicateMediaUseCase, InterleavePagesUseCase, BuildSimilarQueryUseCase
├── data/
│   ├── database/                # Room entities, DAOs, WebClawDatabase
│   ├── datastore/               # PreferencesRepositoryImpl (DataStore)
│   ├── network/                 # UserAgentInterceptor, MediaNetworkInterceptors, RuntimeCredentialsHolder, 14 Retrofit APIs & DTOs
│   ├── mapper/                  # Strict mappers + XXE-safe YouTubeFeedParser (no fabricated metadata, HTTPS enforcement)
│   ├── provider/                # 14 MediaProvider implementations (11 zero-key/hybrid + 3 optional-key) + DefaultProviderRegistry
│   └── repository/              # MediaSessionStore + Repository implementations
├── download/                    # DownloadScheduler, MediaDownloadWorker (@HiltWorker), DownloadNotificationHelper
├── player/                      # ExoPlayerFactory (OkHttpDataSource + memory-conscious LoadControl)
├── di/                          # NetworkModule, DatabaseModule, ProviderModule, RepositoryModule
├── navigation/                  # WebClawRoutes, WebClawAppScaffold, NavHost
└── ui/
    ├── theme/                   # WebClaw dark-first obsidian/cyan/indigo palette, typography, shapes
    ├── components/              # Logo, MediaCard, MediaStaggeredGrid, Skeletons/States, BottomSheet, Adaptive Nav
    └── screens/                 # discover, search (+ visual search), explore, viewer, details, collections, library (+ history), downloads, settings (+ providers)
```

---

## Setup & Build Instructions

### Prerequisites

- **JDK 17** (Temurin / OpenJDK recommended)
- **Android SDK** with Platform **36** and Build-Tools **36.0.0**
- **Android Studio** (or command-line Gradle via the included `./gradlew` wrapper)

### Build locally

```bash
git clone https://github.com/thehardysaint/webclaw-build.git
cd webclaw-build

# Optional: configure local.properties (see API credentials below)
cp local.properties.example local.properties

# Run unit tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug
```

The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Optional API Credential Configuration

Wikimedia Commons, NASA Images, Internet Archive, Openverse, Cleveland Museum of Art (CC0), YouTube (public Atom XML channel feeds), Dailymotion, PeerTube (SepiaSearch), Bluesky (public AT Protocol feeds), Mastodon, and Lemmy work immediately **with zero registration or credentials**.

Closed platforms (**TikTok, X / Twitter, Reddit, Instagram, Twitch, Pinterest, Vimeo**) are accessible via one-tap direct launch cards in **Explore** and the **"Open on:"** strip in **Search**, with optional custom HTTPS frontend URL overrides.

All optional API keys (**YouTube Data API v3** for global search, **Unsplash**, **Pixabay**, **GIPHY**), optional **Bluesky** App Password sign-in (for full global keyword search), custom **Mastodon/Lemmy** server hosts, and custom **YouTube** `UC…` channel IDs can now be configured **directly inside the app** (**Settings → Sources & optional sign-in**) — stored locally on device with no APK rebuild required. You may also copy `local.properties.example` to `local.properties` (`.gitignore`d) for build-time defaults:

```properties
UNSPLASH_ACCESS_KEY=your_unsplash_access_key
PIXABAY_API_KEY=your_pixabay_api_key
GIPHY_API_KEY=your_giphy_api_key
YOUTUBE_API_KEY=your_youtube_data_v3_key
```

Environment variables with the same names are also read automatically by `app/build.gradle.kts` (useful for CI/CD secrets). In production releases, avoid shipping high-privilege keys directly inside client APKs; prefer routing key-protected requests through a dedicated token-broker/proxy or strictly scoped read-only quotas.

Official key registration pages:
- **Unsplash**: https://unsplash.com/developers
- **Pixabay**: https://pixabay.com/api/docs/
- **GIPHY**: https://developers.giphy.com/
- **YouTube Data API v3**: https://console.cloud.google.com/apis/library/youtube.googleapis.com

---

## Testing

- **JVM Unit Tests** (`./gradlew testDebugUnitTest`):
  - `CoreUtilsTest` — URL safety validation, HTML sanitization, file size/duration/ISO-8601 parsing, orientation/resolution/aspect-ratio classification, lossless route ID encoding.
  - `ProviderMappersTest` — Mapping verification for all 8 providers (including missing metadata, HTML stripping, array/string JSON fields, asset manifest enrichment, and YouTube `EXTERNAL_ONLY` policy enforcement).
  - `WikimediaProviderNetworkTest` — `MockWebServer` tests for Retrofit query formatting, `User-Agent` header policy, pagination cursor extraction, HTTP 429 rate-limit error mapping, and malformed JSON handling.
  - `RepositoryAndUseCasesTest` — Cross-provider deduplication, similar-query builder, multi-provider failure isolation, client-side resolution filtering, pagination cursors, and download permission/duplicate/cancel/retry logic.
  - `MediaPreviewPipelineTest` — URL percent-encoding & UTM stripping, Wikimedia `$wgThumbnailSteps` normalization & direct thumbs, Openverse proxy bypass, Ogg Theora external-only routing, NASA/Archive enrichment, candidate URLs, and `MockWebServer` interceptor retries/redirects.
  - `ClevelandArtAndFeaturesTest` — Cleveland Museum of Art CC0 enforcement & `MockWebServer` pagination/rate-limit handling, on-device `ColorPaletteExtractor`, `PlaybackQuality` candidate ordering, saved/history video `detailsResolved` checks, and `Content-Range` header parsing.
  - `SocialAndVideoProvidersTest` — `YouTubeFeedParser` Atom XML parsing, `PeerTube` mapper & `MockWebServer` pagination, `Dailymotion` mapper, `Bluesky` `recordWithMedia`/`handle.invalid`/NSFW label filtering, `Mastodon` GIFV & hashtag parsing, `Lemmy` direct media mapping, `ExternalPlatformCatalog` HTTPS frontend validation, and `RuntimeCredentialsHolder` live overrides.
  - `ViewModelsTest` — `DiscoverViewModel`, `SearchViewModel`, and `ExploreViewModel` state transitions, concurrent refresh handling, pagination deduplication, search history recording/clearing, error & retry flows.
- **Android Instrumented Tests** (`./gradlew connectedDebugAndroidTest`, requires emulator/device):
  - `WebClawDatabaseTest` — In-memory Room persistence tests for bookmarks, favorites, collections, rename/delete, and cross-reference cleanup.

---

## CI/CD

GitHub Actions workflows live in `.github/workflows/`:
- `ci.yml` — Runs unit tests, Android Lint (`lintDebug`), and debug APK compilation (`assembleDebug`) on pushes and pull requests, uploading reports and the debug APK as workflow artifacts.
- `release.yml` — Runs on version tags (`v*`) or manual dispatch to produce named debug & unsigned release APKs with `SHA256SUMS.txt` and draft a GitHub pre-release.

---

## Roadmap & Documentation

- [ROADMAP.md](ROADMAP.md) — Phased development roadmap and current completion status.
- [CHANGELOG.md](CHANGELOG.md) — Release and change history.
- [CONTRIBUTING.md](CONTRIBUTING.md) — Contribution guidelines and instructions for adding new `MediaProvider` integrations.

---

## License

WebClaw is released under the **Apache License 2.0**. See [LICENSE](LICENSE) for full terms.

Third-party media discovered inside WebClaw remains governed by the individual licenses and terms of service of its respective creators and source platforms.

---

## Developer

Created and maintained by **thehardysaint**.
