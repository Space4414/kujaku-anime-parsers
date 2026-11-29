package com.space4414.kujaku.anime.model

data class Anime(val id: String, val title: String, val url: String, val coverUrl: String? = null)

data class AnimeDetails(
    val anime: Anime,
    val synopsis: String? = null,
    val genres: List<String> = emptyList(),
    val status: String? = null,
    val alternativeTitles: List<String> = emptyList(),
)

data class Episode(
    val id: String,
    val animeId: String,
    val title: String,
    val url: String,
    val number: Double? = null,
    val thumbnailUrl: String? = null,
)

data class VideoSource(
    val url: String,
    val quality: String? = null,
    val mimeType: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val audioTracks: List<AudioTrack> = emptyList(),
)

data class AudioTrack(val url: String, val language: String)

data class SubtitleTrack(val url: String, val language: String, val format: String? = null)
