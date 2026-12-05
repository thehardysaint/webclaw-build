# Provider status and credential setup

## Wikimedia Commons — integrated

- API: `https://commons.wikimedia.org/w/api.php`
- Auth: none for the public search endpoint used by this app.
- Implemented: discovery/search, page continuation, thumbnails, image/video MIME metadata, available dimensions, file size, author/license fields, Commons source links.
- The API provides no generic trending or personalized feed here. Discover uses real file search results; topic shortcuts are explicit Commons searches. The Random sort shuffles each returned Commons page locally after an unsorted API request; it is not a platform-wide popularity claim.
- The current GIF and Animations filters both query animated GIF MIME metadata because the provider does not expose a reliable generic animation taxonomy in this integration.
- Commons files may have different licenses, attribution, and reuse requirements. Check each item's source page before reuse or download.

## Not integrated yet

| Provider | Intended value | Credentials / work still needed |
|---|---|---|
| Internet Archive | Public catalog and archived media | Implement and validate advanced-search metadata, identifier details, and item-level access rules. |
| Openverse | Cross-catalog openly licensed images | Evaluate API terms, attribution fields, pagination, and any current authentication requirement. |
| Unsplash | Photography and wallpapers | Requires an Unsplash developer application and API key; follow hotlinking, attribution, and API-use policies. |
| Pixabay | Images and videos | Requires an API key; review current caching, attribution, and redistribution requirements. |
| YouTube | Video discovery and metadata | Requires YouTube Data API credentials/quota and use of the official YouTube player where playback is required. No stream extraction is planned. |
| GIPHY / Tenor | GIF discovery | Requires provider API credentials and compliance with branding, display, and content policies. |
| NASA Image and Video Library | Space and science media | Review API documentation, rate limits, and asset-level rights/credit metadata before integration. |

No key is currently read from source code or needed for the configured provider. When a provider is added, local secrets should be supplied through untracked `local.properties` or a dedicated local secrets file and production credentials through protected CI secrets or a backend. Do not put credentials in BuildConfig values shipped in a public APK unless the provider explicitly considers that key public and has suitable restrictions.
