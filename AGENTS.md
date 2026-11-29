# Agent Guide

## Repository purpose and scope

- This is the standalone Kotlin/JVM anime parser library consumed by the Kujaku Android app.
- Keep website-specific scraping and player resolution in this repository. Keep Android/Media3 UI and transport integration in `Space4414/Kujaku`.
- Do not change the app repository from this project unless the owner explicitly asks.
- Use JDK 17. Run `./gradlew check` (or `gradle check` if the wrapper is unavailable) and add regression tests for parser changes.
- Do not merge pull requests. The owner controls merges.

## Active GitHub state

- Active PR: [#3 Add initial 123Anime source adapter](https://github.com/Space4414/kujaku-anime-parsers/pull/3).
- Working branch: `feature/123anime-source`, base: `main`.
- PR #3 is draft, open, and unmerged. Continue on this branch unless the owner directs otherwise.
- Latest verified branch head at this handoff: `c56a12c58044ec2291e8626109cb6e51ec9401e2`.
- GitHub Actions Build run `46236954150` completed successfully for that exact head commit on 2026-11-29.
- Recheck PR metadata and the newest workflow run before making claims about status. Never merge without explicit owner approval.
- The Kujaku Android integration is tracked separately in [Space4414/Kujaku PR #40](https://github.com/Space4414/Kujaku/pull/40). Keep its dependency pin synchronized to a verified parser commit; do not modify that repository unless asked.

## Implemented 123Anime functionality

- `OneTwoThreeAnimeSource`: search, anime details, AJAX episode listing, server-tab discovery, and video-source resolution.
- `OneTwoThreeAnimeVideoResolver`: observed embed wrapper token extraction (`zrpart2` / `/hs/<token>`), JW-style `/hs/getSources_z` and `/hs/getSources`, legacy `?pl_usn=1` payloads, alternate `/sbv2` player API, and direct media fallback.
- Extracts HLS/MP4 URLs and subtitle tracks from player JSON and HTML. Iframe URLs are not returned as playable sources.
- `OneTwoThreeAnimeHlsParser`: standard HLS master variants, quality labels, subtitle renditions, and bounded nested master expansion.
- `HlsPlaylistRewriter`: generic URI-line and URI-attribute rewriting for keys, maps, renditions, iframe playlists, low-latency parts/preload hints, and relative URLs. The caller supplies the URL mapper.
- `OneTwoThreeAnimeHlsTransformer`: host-specific Echovideo handling, isolated from generic HLS rewriting.

## Echovideo behavior and limitations

- The observed player origin is `https://play2.echovideo.ru`. The resolver and app proxy should apply the site-specific playlist transform only for this origin.
- The transformer decodes newline-separated decimal byte values only if they form a valid UTF-8 `#EXTM3U` playlist. UTF-8 decoding must reject malformed byte sequences rather than silently replacing them.
- For media playlists containing `#EXTINF`, premature `#EXT-X-ENDLIST` markers are removed and one terminal marker is appended. Master playlists are not modified by this rule.
- Player-root `Referer` and `Origin` headers are retained for stream requests.
- Regression tests use synthetic fixtures. No fresh live playlist fixture or end-to-end device playback validation has been committed.
- No AES decryption, CDN access-control bypass, or unobserved segment URL transformation is implemented or claimed.
- Behavioral reference: https://github.com/yuzono/anime-extensions/tree/master/src/en/onetwothreeanime. Keep this implementation independent and respect upstream licensing.

## JitPack publication

- Maven coordinate: `com.github.Space4414:kujaku-anime-parsers:<commit>`.
- The branch includes a Java 17 JitPack configuration (`jitpack.yml`) and Maven publication setup in `build.gradle.kts`.
- Source CI success does not prove that the artifact is available from JitPack. Verify JitPack publication/build logs before changing the app dependency pin.
- Preserve the public Maven coordinates unless the app integration is deliberately changed in both repositories.

## Next work

1. Capture fresh, sanitized player API and HLS playlist fixtures from the current live site. Never commit expiring tokens, cookies, credentials, or personal data.
2. Validate the Echovideo numeric playlist and premature ENDLIST behavior against those fresh responses.
3. Determine from captured evidence whether other servers require special segment paths, headers, AES key handling, initialization map handling, byte ranges, or redirect behavior. Implement only demonstrated behavior with tests.
4. Validate search/detail/episode parsing against current site markup and add fixtures for any gaps.
5. End-to-end test direct HLS and MP4, nested master playlists, media playlists, subtitles, encryption/key URIs, initialization maps, byte ranges, redirects, and seeking in the app.
6. Update this guide whenever implementation state, dependency pins, CI status, or next steps change.

## Engineering rules

- Treat network responses as untrusted input. Handle missing fields, malformed JSON/HTML, redirects, and unsupported hosts without crashing the whole source flow.
- Preserve required request headers and avoid logging sensitive query tokens.
- Keep parsing helpers deterministic and independently testable.
- Do not copy third-party parser source code. Verify licenses and preserve required notices when referencing/adapting behavior.
