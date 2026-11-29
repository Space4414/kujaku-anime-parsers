package dev.space4414.kujaku.anime.source

import dev.space4414.kujaku.anime.model.Anime
import dev.space4414.kujaku.anime.model.Episode
import dev.space4414.kujaku.anime.model.VideoSource

/** A page of source results. [hasNextPage] indicates whether another page can be requested. */
data class AnimePage<T>(
    val items: List<T>,
    val page: Int,
    val hasNextPage: Boolean,
)

/** Implement this interface to add a website to the parser library. */
interface AnimeSource {
    /** Stable, lowercase identifier, for example `onetwothreeanime`. */
    val id: String
    val name: String
    /** Current canonical website origin, without a trailing slash. */
    val baseUrl: String

    fun search(query: String, page: Int = 1): AnimePage<Anime>
    fun getDetails(anime: Anime): Anime
    fun getEpisodes(anime: Anime): List<Episode>
    fun getVideoSources(episode: Episode): List<VideoSource>
}
