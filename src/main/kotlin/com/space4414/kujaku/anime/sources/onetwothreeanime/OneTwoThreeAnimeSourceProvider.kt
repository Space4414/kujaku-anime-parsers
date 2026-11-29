package com.space4414.kujaku.anime.sources.onetwothreeanime

import com.space4414.kujaku.anime.source.AnimeSource
import com.space4414.kujaku.anime.source.AnimeSourceProvider

/** ServiceLoader entry for the built-in 123Anime implementation. */
class OneTwoThreeAnimeSourceProvider : AnimeSourceProvider {
    override fun createSources(): Iterable<AnimeSource> = listOf(OneTwoThreeAnimeSource())
}
