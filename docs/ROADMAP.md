# WebClaw development roadmap

## Phase 1 — Foundation (current)

- [x] Native Android project, Kotlin, Compose, Material 3, DI, Gradle catalog.
- [x] Six primary destinations and a custom dark-first WebClaw design system.
- [x] Provider contract and resilient multi-provider registry.
- [x] Wikimedia Commons search/discovery with continuation tokens and source metadata.
- [x] Room persistence for saved online references, collections, and local browsing/search history.
- [x] DataStore-backed theme and grid-density preferences.
- [x] Image/GIF viewing, supported Commons video playback, source attribution, sharing, and source navigation.
- [x] CI workflow for debug compilation, unit tests, and APK artifacts.
- [x] Validate debug and minified release APK builds and all six JVM unit tests in hosted Android CI (local build remains unavailable here because the sandbox lacks a JDK and Android SDK).
- [x] Check in the official Gradle 8.13 wrapper JAR/scripts and verify the wrapper JAR and distribution checksums.

## Phase 2 — Media discovery

- [ ] Add instrumentation/database and Compose UI tests around provider failures, pagination, saves, and navigation.
- [ ] Add more open providers after reviewing their API terms and attribution requirements (Openverse, Internet Archive, NASA are candidates).
- [ ] Add provider-aware source/type filters and refined pagination when multiple integrations are present.
- [ ] Add explicit pull-to-refresh, filter persistence, and better empty/offline states.
- [ ] Measure and tune network/image caching behavior on physical devices.

## Phase 3 — Media experience

- [ ] Add dedicated details presentation, richer metadata display, and robust full-screen video/orientation handling.
- [ ] Add image pan/zoom regression tests, accessibility semantics, and unsupported-format guidance.
- [ ] Add provider-specific external-player handling where required.

## Phase 4 — Personal library

- [ ] Add authorized download management (progress, cancellation, retry, notifications, Android storage APIs).
- [ ] Add collection cover selection, richer sorting, and resilient saved references when a source disappears.
- [ ] Add import/export of local collections where appropriate.

## Phase 5 — Advanced discovery

- [ ] Add image-based search only through providers that explicitly support it.
- [ ] Add similar-media queries and personalization only after meaningful local interaction data and transparent controls exist.
- [ ] Expand API providers and provider availability/credential configuration.

## Phase 6 — Release readiness

- [x] Add tag-triggered GitHub prerelease automation for a tested, installable debug-signed APK.
- [x] Validate the first hosted Android CI and publish the `v0.1.0` debug-signed GitHub preview APK (hosted CI and release workflow passed).
- [ ] Complete accessibility, privacy, licensing, performance, and low-memory reviews.
- [ ] Add stable production release signing through protected CI secrets; do not commit signing keys.
- [ ] Complete Google Play/release policy setup if store distribution is desired.

## Scope note

The current MVP is not a universal media downloader or a personalized/trending recommendation engine. It searches public Wikimedia Commons metadata and presents the original source and available attribution. Other providers, API-key configuration, reverse image search, and downloads are not yet implemented.
