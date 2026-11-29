# Kujaku Anime Parsers

A standalone Kotlin/JVM library for discovering anime, loading metadata and episodes, and resolving playable video sources for [Kujaku](https://github.com/Space4414/Kujaku).

This project is intentionally independent of Android and of any extension-host runtime. The goal is to keep site parsing reusable, testable, and straightforward to integrate into Kujaku or other Kotlin applications.

## Project status

The repository is at the foundation stage. The core contracts and HTTP layer are being established before individual site adapters are added. **123Anime is the first planned source.** Its live domain and page structure will be treated as source configuration, not assumed to be permanent.

## Architecture

- **Models:** app-neutral anime, episode, and video-source data.
- **Source API:** a consistent contract for search, details, episodes, and video resolution.
- **Network layer:** a replaceable HTTP client with a default OkHttp implementation.
- **Site adapters:** isolated implementations for individual websites.
- **Extractors:** reusable host-specific video resolvers, kept separate from catalogue parsing.

Site adapters should not depend on Android classes, app UI models, or Kotatsu/Aniyomi extension APIs.

## Requirements

- JDK 17+
- Gradle 8.14+

Build and run tests:

```bash
gradle test
```

## Adding a source

Implement `AnimeSource`, provide a stable source ID and display name, then register the implementation with `AnimeSourceRegistry`. Keep selectors and site-specific response handling inside that adapter. Shared hoster logic belongs in reusable extractors.

## Licensing and third-party sources

This project is licensed under Apache License 2.0. That does **not** automatically relicense third-party parser implementations. Before adapting code from another project, verify the original repository and file-level licenses, preserve required notices, and document the upstream source and modifications.
