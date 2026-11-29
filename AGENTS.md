# Agent Guide

## Repository purpose and scope

- This is the standalone Kotlin/JVM anime parser library consumed by the Kujaku Android app.
- Keep website-specific scraping and player resolution in this repository. Keep Android/Media3 UI and transport integration in `Space4414/Kujaku`.
- Do not change the app repository from this project unless the owner explicitly asks.
- Use JDK 17. Run `./gradlew check` (or `gradle check` if the wrapper is unavailable) and add regression tests for parser changes.
- Do not merge pull requests. The owner controls merges.

## Active work and GitHub state

- Active PR: [#3 Add initial 123Anime source adapter](https://github.com/Space4414/kujaku-anime-parsers/pull/3).
- Working branch: `feature/123anime-source`, base: `main`.
- PR #3 is draft, open, and unmerged. Continue on this branch unless the owner directs otherwise.
- Latest known feature implementation commit before JitPack publication configuration: `f812a17be7a35d9c23ddbc49477a8ed300ec9aee`.
- The owner reported the parser PR CI green on 2026-11-29. Always inspect the latest GitHub Actions run before claiming current CI status.
- This library is being consumed by Kujaku PR #40. Keep the app's dependency pin synchronized to a verified parser commit.

## Implemented 123Anime functionality

Source implementation:
- `src/main/kotlin/com/space4414/kujaku/anime/sources/onetwothreeanime/OneTwoThreeAnimeSource.kt`
- Search, anime details, AJAX episode-list parsing, server-tab discovery, and video-source resolution.
- Default base URL is `https://123animehub.cc`; callers can override it for verified mirrors.
- The adapter follows the site's `/ajax/film/sv` and `/ajax/episode/info` endpoints and delegates embed resolution to `OneTwoThreeAnimeVideoResolver`.
- It deliberately does not return iframe URLs as playable media.

Resolver and HLS parsing:
- `OneTwoThreeAnimeVideoResolver.kt` handles observed embed wrapper token extraction (`zrpart2` / `/hs/<token>`), JW-style `/hs/getSources_z` and `/hs/getSources` requests, legacy `?pl_usn=1` payloads, and the alternate `/sbv2` player endpoint.
- It extracts direct HLS/MP4 URLs and subtitle tracks exposed by player JSON or HTML.
- `OneTwoThreeAnimeHlsParser.kt` parses standard HLS master playlists, quality variants, and subtitle rendition groups. Nested standard master playlists are expanded to a bounded depth.
- Regression tests cover parser selectors, resolver payloads, HLS variants, subtitle tracks, and playlist rewriting. Check the current test tree before adding duplicate tests.

Shared playback utility:
- `src/main/kotlin/com/space4414/kujaku/anime/playback/HlsPlaylistRewriter.kt` rewrites HLS URI lines and URI attributes using a caller-supplied URL mapper.
- It resolves relative URLs and covers common HLS references including keys, initialization maps, media renditions, iframe playlists, and low-latency parts/preload hints.
- It does not run a proxy server, fetch media, decrypt content, or implement any host-specific obfuscation.

## JitPack publication

- Kujaku consumes this library as `com.github.Space4414:kujaku-anime-parsers:<commit>`.
- The initial app CI failure was caused by Gradle being unable to resolve `com.github.Space4414:kujaku-anime-parsers:f812a17`.
- The project previously lacked an explicit Maven publication and Java 17 JitPack configuration. The active branch now configures the `maven-publish` plugin/publication in `build.gradle.kts` and adds `jitpack.yml` with `openjdk17`.
- Verify JitPack successfully builds and publishes the latest commit before updating the Kujaku app dependency pin. Do not assume the publication is available just because the source CI passes.
- Preserve the library's public Maven coordinates unless the app integration is deliberately changed in both repositories.

## 123Anime Echovideo playlist behavior now covered

- The current upstream Aniyomi 123Anime extractor documents that the Echovideo player may return numeric-byte-encoded HLS playlists and media playlists with premature `#EXT-X-ENDLIST` tags.
- `playback/OneTwoThreeAnimeHlsTransformer.kt` now independently decodes numeric UTF-8 playlist bytes only when they form a valid `#EXTM3U` document, then normalizes ENDLIST placement for media playlists.
- `OneTwoThreeAnimeVideoResolver` preserves the embed player's root `Referer` and `Origin` headers across JW, legacy, SubV2, and direct-media fallback paths, and applies the transform before parsing an Echovideo master playlist.
- The app's Media3 proxy applies the same transform only when the selected source's `Origin` is `https://play2.echovideo.ru`.
- The behavior is regression-tested with synthetic fixtures. It has not yet been validated against a freshly captured live playlist from the current site.
- Upstream behavioral reference: https://github.com/yuzono/anime-extensions/tree/master/src/en/onetwothreeanime (Apache-2.0). Do not copy source code; preserve the independent implementation.

## Current limitations and next work

1. Verify the JitPack artifact for the latest branch commit. If it fails, inspect its build log and fix publication/build configuration before changing the app pin.
2. Continue investigating the current `123animehub.cc` player flow. The current resolver supports known endpoint shapes but has not yet been proven against a fresh, real playback response end to end.
3. Capture representative, sanitized player API and HLS playlist fixtures from the current site. Never commit live expiring tokens, cookies, credentials, or personal data.
4. Validate the Echovideo numeric-playlist and ENDLIST behavior against a fresh, sanitized response from the current site. Then determine whether other servers use transformed segment paths, special headers, AES key handling, or unusual byte ranges. Implement only behavior demonstrated by captured fixtures and tests.
5. Keep standard HLS rewriting generic. Put site-specific behavior in a clearly named 123Anime resolver/transformer rather than adding speculative heuristics to the shared rewriter.
6. Validate direct HLS and MP4 sources, nested master playlists, media playlists, subtitles, encryption/key URIs, initialization maps, byte ranges, redirects, and seek behavior. App/device playback still requires real-world validation.

## Engineering rules

- Treat network response content as untrusted input. Handle missing fields, malformed JSON/HTML, redirects, and unsupported hosts without crashing the whole source flow.
- Preserve request headers/referers required by the host and avoid logging sensitive query tokens.
- Keep parser logic testable with pure parsing helpers and deterministic fixtures.
- Do not copy third-party parser source code. Verify licenses before adapting any implementation and preserve required notices.
- Update this file when implementation state, dependency pins, or next steps change.
