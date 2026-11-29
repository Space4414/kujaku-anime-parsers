# Kujaku Anime Parsers

A standalone Kotlin/JVM library for anime website parsers used by [Kujaku](https://github.com/Space4414/Kujaku).

The goal is to keep website-specific scraping and stream extraction outside the Android application. Kujaku consumes shared models and the `AnimeSource` contract, while each website parser lives in its own package.

## Project status

**First source adapter in progress: 123Anime.** The initial adapter supports catalogue search, anime details, episode listing, server discovery, and direct media URLs exposed by a player page. The adapter does not treat iframe URLs as playable streams. Standard HLS master playlists are expanded into quality-specific variant playlists, including nested master playlists and subtitle rendition groups. Subtitle tracks exposed by player APIs and HTML track elements are also extracted. Host-specific obfuscated segment playlists remain unsupported.

The 123Anime base URL defaults to `https://123animehub.cc` and can be overridden when constructing `OneTwoThreeAnimeSource`, because source domains and mirrors can change. The player resolver now follows the embed wrapper token, checks the JW-style source API endpoints, falls back to the legacy player payload, and then tries the alternate SubV2 player API. Direct HLS and MP4 URLs are returned with the player-origin headers needed by many hosts. Standard HLS master playlists are fetched and expanded into their relative or absolute quality variants, preserving playback headers. Media playlists are kept intact; encrypted or host-obfuscated segment rewriting still requires a playback proxy and is not claimed as supported. Subtitle tracks are attached to each `VideoSource` with URL, language, and format metadata. Standard HLS master playlists are fetched and expanded into their relative or absolute quality variants, preserving playback headers. Media playlists are kept intact; encrypted or host-obfuscated segment rewriting still requires a playback proxy and is not claimed as supported.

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

## Adding a source

Implement `AnimeSource`, provide a stable source ID and display name, then register the implementation with `AnimeSourceRegistry`. Keep selectors and site-specific response handling inside that adapter. Shared hoster logic belongs in reusable extractors.

## Licensing and third-party sources

This project is licensed under Apache License 2.0. That does **not** automatically relicense third-party parser implementations. Before adapting code from another project, verify the original repository and file-level licenses, preserve required notices, and document the upstream source and modifications. The 123Anime adapter in this branch is an independent implementation of the site's observed page and AJAX behavior, not a copy of an extension implementation.
