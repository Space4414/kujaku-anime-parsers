package com.space4414.kujaku.anime.source

import com.space4414.kujaku.anime.model.*

/** Contract implemented by each website-specific anime parser. */
interface AnimeSource {
    /** Stable machine-readable identifier, unique within the registry. */
    val id: String
    val name: String
    /** Canonical source homepage. */
    val baseUrl: String

    suspend fun search(query: String, page: Int = 1): List<Anime>
    suspend fun getDetails(anime: Anime): AnimeDetails
    suspend fun getEpisodes(anime: Anime): List<Episode>
    suspend fun getVideoSources(episode: Episode): List<VideoSource>
}
