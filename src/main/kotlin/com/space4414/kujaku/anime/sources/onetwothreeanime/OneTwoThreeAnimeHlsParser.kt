package com.space4414.kujaku.anime.sources.onetwothreeanime

import com.space4414.kujaku.anime.model.AudioTrack
import com.space4414.kujaku.anime.model.SubtitleTrack
import com.space4414.kujaku.anime.model.VideoSource
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Parses standard HLS master playlists and associates subtitle renditions with variants. */
internal object OneTwoThreeAnimeHlsParser {
    fun parseMasterPlaylist(body: String, playlistUrl: String, headers: Map<String, String> = emptyMap()): List<VideoSource> {
        if (!body.lineSequence().any { it.trim().equals("#EXTM3U", ignoreCase = true) }) return emptyList()
        val base = playlistUrl.toHttpUrlOrNull() ?: return emptyList()
        val lines = body.lineSequence().map(String::trim).toList()
        val subtitleGroups = linkedMapOf<String, MutableList<SubtitleTrack>>()
        val audioGroups = linkedMapOf<String, MutableList<AudioTrack>>()
        val variants = linkedMapOf<String, VideoSource>()
        var pendingAttributes: Map<String, String>? = null
        for (line in lines) {
            if (line.isBlank()) continue
            if (line.startsWith("#EXT-X-MEDIA:", ignoreCase = true)) {
                val attributes = parseAttributes(line.substringAfter(":"))
                val mediaType = attributes["TYPE"]
                if (mediaType.equals("SUBTITLES", ignoreCase = true) ||
                    mediaType.equals("AUDIO", ignoreCase = true)
                ) {
                    val group = attributes["GROUP-ID"].orEmpty()
                    val uri = attributes["URI"].orEmpty()
                    if (uri.isBlank()) continue
                    val resolved = base.resolve(uri)?.toString()
                    val parsed = resolved?.toHttpUrlOrNull()
                    if (group.isNotBlank() && parsed != null &&
                        (parsed.scheme == "http" || parsed.scheme == "https")
                    ) {
                        val language = attributes["LANGUAGE"]?.takeIf(String::isNotBlank)
                            ?: attributes["NAME"]?.takeIf(String::isNotBlank) ?: "Unknown"
                        if (mediaType.equals("SUBTITLES", ignoreCase = true)) {
                            val format = parsed.encodedPath.substringAfterLast(".", "").takeIf(String::isNotBlank)
                            subtitleGroups.getOrPut(group) { mutableListOf() }
                                .add(SubtitleTrack(resolved, language, format))
                        } else {
                            audioGroups.getOrPut(group) { mutableListOf() }
                                .add(AudioTrack(resolved, language))
                        }
                    }
                }
                continue
            }
            if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                pendingAttributes = parseAttributes(line.substringAfter(":"))
                continue
            }
            if (line.startsWith("#")) continue
            val attributes = pendingAttributes ?: continue
            pendingAttributes = null
            val resolved = base.resolve(line)?.toString() ?: continue
            val parsed = resolved.toHttpUrlOrNull() ?: continue
            if ((parsed.scheme != "http" && parsed.scheme != "https") || !parsed.encodedPath.endsWith(".m3u8", true)) continue
            val height = attributes["RESOLUTION"]?.substringAfter("x", "")?.toIntOrNull()
            val quality = attributes["NAME"]?.takeIf(String::isNotBlank)
                ?: height?.let { "${it}p" }
                ?: attributes["AVERAGE-BANDWIDTH"]?.toLongOrNull()?.let { "${it / 1000} kbps" }
                ?: attributes["BANDWIDTH"]?.toLongOrNull()?.let { "${it / 1000} kbps" }
            val subtitles = attributes["SUBTITLES"]?.let { subtitleGroups[it].orEmpty() }.orEmpty()
            val audioTracks = attributes["AUDIO"]?.let { audioGroups[it].orEmpty() }.orEmpty()
            variants.putIfAbsent(resolved, VideoSource(
                url = resolved, quality = quality, mimeType = "application/vnd.apple.mpegurl",
                headers = headers,
                subtitles = subtitles.distinctBy { it.url },
                audioTracks = audioTracks.distinctBy { it.url },
            ))
        }
        return variants.values.toList()
    }

    private fun parseAttributes(value: String): Map<String, String> {
        val attributes = linkedMapOf<String, String>()
        val regex = Regex("""(?:^|,)\s*([A-Z0-9-]+)=("[^"]*"|[^,]*)""", RegexOption.IGNORE_CASE)
        regex.findAll(value).forEach { match ->
            attributes[match.groupValues[1].uppercase()] = match.groupValues[2].trim().removeSurrounding("\"")
        }
        return attributes
    }
}