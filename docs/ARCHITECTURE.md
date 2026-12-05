# Architecture overview

WebClaw is a native, single-activity Android app. Compose owns the presentation layer; state is exposed through lifecycle-aware `StateFlow` from Hilt-provided ViewModels.

```text
Compose screens / navigation
        ↓ actions and StateFlow
ViewModels
        ↓
MediaRepository (domain contract)
        ├── MediaProviderRegistry → MediaProvider implementations → Retrofit / OkHttp
        └── Room DAOs → saved media, collections, browsing history, search history

UserPreferencesRepository → Preferences DataStore
```

## Key boundaries

- `domain/model`: provider-neutral media and paging types.
- `domain/provider`: provider contract and resilient registry.
- `domain/repository`: application-facing repository contract.
- `data/provider/wikimedia`: MediaWiki API DTOs, API client, mapper, and provider.
- `data/local`: Room entities and DAOs.
- `data/repository`: provider aggregation and local persistence implementation.
- `data/preferences`: DataStore-backed appearance settings.
- `ui`: Compose screens, ViewModels, theme, and navigation.

The registry keeps each provider request isolated. A failing source is reported as a provider error while successful sources continue to contribute results; the repository throws only when every configured provider fails. Continuation tokens are kept per provider so aggregation can be extended without changing screen models.

## Current provider

Wikimedia Commons is the only configured provider. It uses the public MediaWiki Action API over HTTPS and does not require an API key. Each media result retains its Commons page ID, file URL, page URL, available author/license metadata, dimensions, MIME type, and timestamp. License and attribution metadata vary by file; the viewer must not imply that all files share one license.

## Persistence and privacy

Bookmarks store a reference and provider-supplied metadata, not a copy of the media. Collections reference saved items. Recent searches and viewed items remain in the local Room database and can be cleared from Settings. No analytics or account system is included.

## Networking and media

Retrofit uses kotlinx.serialization, with OkHttp timeouts and a descriptive Wikimedia User-Agent. Coil handles remote image and GIF rendering. Media3 is used for compatible direct video URLs; platform-restricted services will need their official player or an external source action rather than stream extraction.
