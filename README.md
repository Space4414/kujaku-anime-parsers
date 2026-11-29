# Kujaku Anime Parsers

A standalone Kotlin/JVM library for anime website parsers used by [Kujaku](https://github.com/Space4414/Kujaku).

The goal is to keep website-specific scraping and stream extraction outside the Android application. Kujaku consumes shared models and the `AnimeSource` contract, while each website parser lives in its own package.

## Project status

**Foundation in progress.** Shared models, the source contract and registry, HTTP/HTML infrastructure, and a CI build are being established first.

The first planned website adapter is **123Anime**. Its implementation will follow verification of the canonical site URL, current page structure, and playback flow. This project does not assume or invent a source URL or API endpoint.

## Architecture

- `model/`: source-independent anime, episode, video, and subtitle models.
- `source/`: the `AnimeSource` contract and source registry.
- `net/`: shared OkHttp transport and Jsoup document parsing.
- `sources/<source-id>/`: website-specific parser implementations.

Each source implements search, details, episode listing, and video-source extraction. Site-specific selectors, endpoints, cookies, and hoster behavior stay inside that source or a reusable extractor.

## Requirements

- JDK 17
- Gradle 8.14.3 or compatible

## Build and test

```bash
gradle check
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
