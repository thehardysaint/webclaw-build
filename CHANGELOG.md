# Changelog

## 0.1.0 — Foundation

- Created the native Kotlin and Jetpack Compose Android foundation.
- Added a custom WebClaw dark-first design system, the supplied globe-and-pins launcher/app-header icon, and six-destination navigation.
- Added the provider contract and a real Wikimedia Commons API integration for search and discovery.
- Added local saved-media, collection, browsing-history, and search-history persistence with Room.
- Added persistent appearance preferences with DataStore.
- Added image/GIF viewing, Commons video playback where the source format is supported by Media3, attribution, sharing, and opening the original source.
- Added Android CI for compilation, unit tests, debug APK creation, and artifact upload, plus a tag-triggered sideloadable GitHub prerelease workflow. The preview uses an ephemeral debug signing key and is not a production/Play Store release.

This is an early MVP. See [README](README.md) and [docs/ROADMAP.md](docs/ROADMAP.md) for current limitations and next steps.
