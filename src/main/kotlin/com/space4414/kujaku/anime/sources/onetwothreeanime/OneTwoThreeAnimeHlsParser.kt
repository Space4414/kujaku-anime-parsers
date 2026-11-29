package com.space4414.kujaku.anime.sources.onetwothreeanime

import com.space4414.kujaku.anime.model.VideoSource
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Parser for RFC 8216-style HLS master playlists. It intentionally leaves media
 * playlists untouched because rewriting encrypted or host-obfuscated segments needs
 * a playback proxy, not just URL extraction.
 */
internal object OneTwoThreeAnimeHlsParser {
    fun parseMasterPlaylist(
        body: String,
        playlistUrl: String,
        headers: Map<String, String> = emptyMap(),
    ): List<VideoSource> {
        if (!body.lineSequence().any { it.trim().equals("#EXTM3U", ignoreCase = true) }) {
            return emptyList()
        }

        val base = playlistUrl.toHttpUrlOrNull() ?: return emptyList()
        val lines = body.lineSequence().map(String::trim).toList()
        val variants = linkedMapOf<String, VideoSource>()
        var pendingAttributes: Map<String, String>? = null

        for (line in lines) {
            if (line.isBlank()) continue
            if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                pendingAttributes = parseAttributes(line.substringAfter(':'))
                continue
            }
            if (line.startsWith("#")) continue

            val attributes = pendingAttributes ?: continue
            pendingAttributes = null
            val resolved = base.resolve(line)?.toString() ?: continue
            val parsed = resolved.toHttpUrlOrNull() ?: continue
            if (parsed.scheme != "http" && parsed.scheme != "https") continue
            if (!parsed.encodedPath.endsWith(".m3u8", ignoreCase = true)) continue

            val resolution = attributes["RESOLUTION"]
            val height = resolution?.substringAfter('x', "")?.toIntOrNull()
            val quality = attributes["NAME"]?.takeIf(String::isNotBlank)
                ?: height?.let { "${it}p" }
                ?: attributes["AVERAGE-BANDWIDTH"]?.toLongOrNull()?.let { "${it / 1000} kbps" }
                ?: attributes["BANDWIDTH"]?.toLongOrNull()?.let { "${it / 1000} kbps" }

            variants.putIfAbsent(
                resolved,
                VideoSource(
                    url = resolved,
                    quality = quality,
                    mimeType = "application/vnd.apple.mpegurl",
                    headers = headers,
                ),
            )
        }
        return variants.values.toList()
    }

    private fun parseAttributes(value: String): Map<String, String> {
        val attributes = linkedMapOf<String, String>()
        val regex = Regex("""(?:^|,)\\s*([A-Z0-9-]+)=(\"[^\"]*\"|[^,]*)""", RegexOption.IGNORE_CASE)
        regex.findAll(value).forEach { match ->
            attributes[match.groupValues[1].uppercase()] =
                match.groupValues[2].trim().removeSurrounding("\"")
        }
        return attributes
    }
}
