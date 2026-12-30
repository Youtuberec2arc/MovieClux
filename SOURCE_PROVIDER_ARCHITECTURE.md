# HindiAnimestuff source-provider architecture (v1.6.0 integration scaffold)

## What changed
- Added `android/app/src/main/assets/source-providers.json` as the single Android provider registry.
- Added `SourceProviderRegistry.kt` to parse enabled direct-media providers and validate URL hosts.
- Initialized the registry in `MainActivity` before the app catalog/player is created.
- Updated `Data.kt` to use the registry when deciding which episode links can be sent to ExoPlayer.
- Added `assets/source-providers.js` and loaded it on the web watch page before `player.js`.
- Updated the web player to reject URLs outside the enabled direct-media host allowlist.

## Current provider
Only the existing `workers.dev` direct-link host is enabled. This preserves the existing HindiAnimestuff playback behavior; it does not add new video catalogs or remote resolver services.

## Why NeuroVerse providers were not copied
The supplied NeuroVerse ZIP is an Android APK/package, not the source code for its resolver engines. Its `assets/extensions/official-repo.json` is a manifest describing provider IDs, engine types and endpoints. It does not contain the implementation of those engines. A manifest entry alone cannot resolve an episode into a playable URL.

Some listed providers are third-party streaming/embed services. This integration does not copy or automate those services. Add only provider APIs you own or are licensed to use, with their documented request/response contract and permission to distribute the resulting streams.

## Adding an authorized direct provider
Add a provider object to both:
- `android/app/src/main/assets/source-providers.json`
- `assets/source-providers.js` (`config.providers`)

Use:
- `type`: `direct`
- `hosts`: exact hostnames or parent domain suffixes
- `platforms`: `android` and/or `web` in the Android JSON
- `enabled`: `true` only after testing and confirming authorization

The provider must return a direct HTTP(S) media URL (for example, a licensed MP4 or HLS manifest). HTML/embed pages are intentionally not treated as media files.

## Build and validation
The source ZIP has not been compiled in this environment. Build the Android project with its configured Gradle wrapper/CI workflow and test playback using a licensed test stream on both Android and the website.

## Audit continuation

- The Android registry is loaded in `MainActivity` before navigation is composed.
- `Data.kt` uses the registry when building `playableEps`; only approved direct URLs are sent to ExoPlayer.
- `templates/watch.html` loads the web registry before `player.js`, and the web player checks direct URLs before attaching them.
- The supplied catalog contains 1,878 items and 21,274 encoded episode-quality URLs. The most common existing host is `icy-feather-221c.jakcminasi.workers.dev`.
- JavaScript syntax checks passed for `assets/source-providers.js` and `assets/player.js`.
- Android compilation and real-stream playback remain unverified. This archive has no Gradle wrapper.
- The NeuroVerse APK's extension manifest is not the resolver implementation. Its third-party providers were not falsely marked as working; provider-specific, authorized resolver source/API contracts are still required.
