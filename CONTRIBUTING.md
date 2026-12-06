# Contributing to WebClaw

Contributions are welcome! Please follow the guidelines below to keep WebClaw reliable, respectful of creators, and easy to maintain.

## Ground Rules

1. **No fake features or placeholder data** — never present hardcoded mock items as live internet content or wire up decorative buttons without real actions.
2. **Never commit secrets** — keep API keys, signing keystores, and `local.properties` strictly untracked.
3. **Respect provider terms & licensing** — preserve author attribution and license metadata; never bypass paywalls, DRM, robots restrictions, or extract protected video streams.
4. **Never fabricate metadata** — leave optional fields `null` when a source does not supply them.
5. **Isolate provider failures** — one slow or failing provider must never crash the app or block healthy providers.

## Local Setup

1. Install **JDK 17** and **Android SDK 36**.
2. Clone the repository and create `local.properties` from `local.properties.example` if you want to test optional API-key providers.
3. Run checks before opening a pull request:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```

## Adding a New Media Provider

1. Add a new enum entry to `ProviderId` in `domain/model/ProviderModels.kt` (accurately setting `requiresApiKey`, `apiKeyPropertyName`, and `apiDocsUrl`).
2. Define the Retrofit service interface and `@Serializable` DTOs under `data/network/api/`.
3. Implement a dedicated mapper under `data/mapper/` that:
   - validates/upgrades all external URLs with `UrlValidator.sanitizeHttpsUrl`,
   - strips untrusted HTML with `HtmlCleaner.stripHtml`,
   - sets honest `PlaybackMode` and `DownloadPermission` values.
4. Implement `MediaProvider` under `data/provider/` returning `ProviderResult` via `ProviderErrorMapper`.
5. Register the Retrofit API and provider in `di/AppModules.kt`.
6. Add unit tests covering mapping edge cases, null fields, and error handling in `app/src/test/`.
7. Update the provider table in `README.md` and `local.properties.example` (if an API key is required).

## Pull Request Checklist

- [ ] Code compiles cleanly with Kotlin official code style.
- [ ] Relevant unit tests added/updated and passing (`./gradlew testDebugUnitTest`).
- [ ] Android Lint passes without new errors (`./gradlew lintDebug`).
- [ ] Debug APK builds (`./gradlew assembleDebug`).
- [ ] No secrets or generated build artifacts committed.
- [ ] Documentation updated when adding features or configuration keys.
