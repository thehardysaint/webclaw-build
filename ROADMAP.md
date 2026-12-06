# WebClaw Development Roadmap

This roadmap tracks WebClaw's incremental progress from initial native Android foundation to a full release candidate. Items are marked strictly based on verified, working implementation.

## Phase 1 — Foundation *(Completed)*
- [x] Native Android Kotlin + Gradle Kotlin DSL project with centralized version catalog (`gradle/libs.versions.toml`)
- [x] Dark-first Material 3 design system (Dark, Light, Follow-system themes), custom typography, adaptive vector logo & monochrome themed icon
- [x] Adaptive edge-to-edge navigation across all 6 main destinations (`Discover`, `Search`, `Explore`, `Collections`, `Library`, `Settings`)
- [x] Room database (`saved_media`, `collections`, `collection_media_cross_ref`, `search_history`, `view_history`, `downloads`)
- [x] DataStore preferences repository with real persisted settings
- [x] Hilt dependency injection + Hilt-backed WorkManager configuration
- [x] GitHub Actions CI & Release workflows (`.github/workflows/ci.yml`, `release.yml`)

## Phase 2 — Media Discovery *(Completed — Core; Keyed Providers Ready for Credentials)*
- [x] Modular `MediaProvider` interface and `ProviderRegistry`
- [x] Per-provider concurrent execution, timeouts, error classification, and partial failure isolation
- [x] Zero-key provider: **Wikimedia Commons** (search, featured/quality category discovery, details, continuation pagination)
- [x] Zero-key provider: **NASA Image and Video Library** (search, discovery, `/asset/{id}` stream & full-res resolution)
- [x] Zero-key provider: **Internet Archive** (advanced search, sorting, `/metadata/{id}` file resolution)
- [x] Zero-key provider: **Openverse** (openly licensed image catalog search, orientation/size/category mapping, details)
- [x] Zero-key provider: **Cleveland Museum of Art Open Access** (CC0 1.0 paintings, prints, drawings & museum photography with direct CDN images)
- [x] Zero-key / hybrid providers: **YouTube** (official public Atom XML channel feeds + optional Data API v3 key), **Dailymotion** (public Data API), **PeerTube / SepiaSearch**, **Bluesky** (public AT Protocol feeds + optional App Password global search), **Mastodon** (customizable ActivityPub instance + optional Bearer token), and **Lemmy** (customizable federated community instance)
- [x] Social & video clients direct launch hub (**YouTube, TikTok, X/Twitter, Reddit, Instagram, Twitch, Pinterest, Vimeo**) with optional custom HTTPS frontend base URLs and in-app local credential settings
- [x] Scroll performance & lag overhaul (draw-phase shimmer, hardware/inexact Coil decode caps, `@Immutable` domain models, multi-provider straggler cutoff, `Dispatchers.Default` aggregation)
- [x] Optional API-key providers implemented (`Unsplash`, `Pixabay`, `GIPHY`, `YouTube`) with safe `local.properties` / env-var injection and `REQUIRES_API_KEY` status indicators
- [x] Infinite-scrolling masonry `Discover` feed with pull-to-refresh, media-type filters, sort selector, and cross-provider deduplication
- [x] Universal `Search` with filters (type, source, orientation, minimum resolution, aspect ratio, date range, sort), suggestions, and history

## Phase 3 — Media Experience *(Completed — Core)*
- [x] Full-screen `HorizontalPager` universal viewer with swipe navigation
- [x] High-resolution image viewer with pinch-to-zoom, double-tap zoom, clamped pan, and fit-to-screen reset
- [x] Animated GIF & WebP viewing via Coil 3 with pause, resume, and replay controls
- [x] SVG vector decoding via Coil 3 (`coil-svg`)
- [x] In-app video playback via AndroidX Media3 ExoPlayer (`TextureView` surface, poster-until-first-frame, play/pause, `-10s`/`+10s` skip, seek, speed badge, aspect ratio, mute, buffering, retry, lifecycle awareness)
- [x] Platform-compliant external-only playback card (e.g. YouTube, Ogg Theora) and unsupported-format fallback
- [x] Dedicated Media Details screen showing only source-supplied metadata, license/attribution card, clickable tags, and native Android sharing
- [x] Picture-in-Picture transition controls inside active video playback (with auto-hidden overlay chrome)
- [ ] Multi-page PDF/document inline preview renderer (currently shows clear fallback + open external source)

## Phase 4 — Personal Library *(Completed — Core)*
- [x] Custom Collections (create, rename, delete, cover thumbnails, descriptions, search, sort, share link summaries)
- [x] Lightweight online bookmarks vs. offline downloaded file separation
- [x] Favorites smart board
- [x] Local browsing history (recently viewed media, past queries, recent providers) with individual & bulk deletion
- [x] Background WorkManager + MediaStore Download Manager (progress, notifications, cancel, retry, duplicate prevention, license enforcement)
- [x] HTTP Range-based pause/resume for large partially downloaded video files (`206 Partial Content` staged `.part` resume)

## Phase 5 — Advanced Discovery *(In Progress)*
- [x] Image-Based Discovery screen (device image picker / URL input, dimension & orientation extraction, related in-app search, opt-in external Google Lens / TinEye lookup)
- [x] "Find similar" keyword-based cross-provider discovery from Media Details
- [x] Local media-type prioritization & hideable Explore categories
- [x] On-device dominant color palette extraction & tap-to-add color tone search in Image-Based Discovery
- [ ] Direct OAuth2 client-credentials flow for higher-quota Openverse usage
- [ ] Additional open providers (e.g. Tenor, Metropolitan Museum API, Europeana, Pexels)

## Phase 6 — Optimization & Release *(Planned)*
- [x] Comprehensive JVM unit tests (mappers, MockWebServer provider test, repository failure isolation, ViewModels, downloads)
- [x] In-memory Room instrumented database test
- [ ] Compose UI end-to-end tests in CI (emulator matrix)
- [ ] Baseline Profiles & startup/scroll benchmarking
- [ ] Signed release keystore pipeline via GitHub Secrets
- [ ] Verified device screenshots in README
- [ ] Accessibility audit (TalkBack traversal, dynamic font scaling)
