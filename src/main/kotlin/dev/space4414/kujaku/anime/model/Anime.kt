package dev.space4414.kujaku.anime.model

/** A source-independent anime entry. [url] is the canonical URL understood by its source. */
data class Anime(
    val id: String,
    val title: String,
    val url: String,
    val posterUrl: String? = null,
    val alternativeTitles: List<String> = emptyList(),
    val synopsis: String? = null,
    val genres: List<String> = emptyList(),
    val status: AnimeStatus = AnimeStatus.UNKNOWN,
    val releaseYear: Int? = null,
    val rating: Double? = null,
)

enum class AnimeStatus { ONGOING, COMPLETED, UPCOMING, HIATUS, UNKNOWN }

/** An episode belonging to an [Anime] entry. */
data class Episode(
    val id: String,
    val animeId: String,
    val title: String,
    val url: String,
    val number: Float? = null,
    val season: Int? = null,
    val thumbnailUrl: String? = null,
    val description: String? = null,
)

/** A playable stream returned by a source or a video extractor. */
data class VideoSource(
    val url: String,
    val quality: String? = null,
    val mimeType: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<Subtitle> = emptyList(),
    val isDefault: Boolean = false,
)

data class Subtitle(
    val url: String,
    val language: String? = null,
    val format: String? = null,
    val headers: Map<String, String> = emptyMap(),
)
