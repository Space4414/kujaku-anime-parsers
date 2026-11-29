package com.space4414.kujaku.anime.playback

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * Normalizes the non-standard HLS playlist format observed on 123Anime's
 * Echovideo-backed player. This is intentionally separate from the generic
 * [HlsPlaylistRewriter] so other HLS providers are not modified.
 *
 * Some Echovideo responses encode the complete UTF-8 playlist as one decimal
 * byte value per line. The media playlist can also contain premature
 * #EXT-X-ENDLIST tags. We decode only when the bytes form a valid UTF-8
 * #EXTM3U document, then move the end marker to the actual end of a VOD media playlist.
 */
object OneTwoThreeAnimeHlsTransformer {
    const val ECHOVIDEO_ORIGIN = "https://play2.echovideo.ru"

    fun isEchovideoOrigin(origin: String?): Boolean =
        origin?.trim()?.trimEnd('/')?.equals(ECHOVIDEO_ORIGIN, ignoreCase = true) == true

    /**
     * Decode a numeric-byte playlist if present, then normalize the ENDLIST
     * marker for media playlists. Master playlists and invalid payloads remain
     * unchanged apart from successful numeric decoding.
     */
    fun transformPlaylist(playlistBody: String): String {
        val decoded = decodeNumericPlaylist(playlistBody)
        return moveEndListToPlaylistEnd(decoded)
    }

    private fun decodeNumericPlaylist(body: String): String {
        val tokens = body.split(Regex("[\\r\\n]+"))
            .map(String::trim)
            .filter(String::isNotEmpty)
        if (tokens.isEmpty()) return body

        val values = tokens.map { token ->
            token.toIntOrNull()?.takeIf { it in 0..255 } ?: return body
        }
        val bytes = ByteArray(values.size) { values[it].toByte() }
        val decoded = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
                .removePrefix(0xFEFF.toChar().toString())
        }.getOrNull() ?: return body

        return decoded.takeIf { it.trimStart().startsWith("#EXTM3U") } ?: body
    }

    private fun moveEndListToPlaylistEnd(body: String): String {
        val lines = body.lines()
        if (lines.none { it.trimStart().startsWith("#EXTINF:", ignoreCase = true) }) {
            return body
        }

        val withoutPrematureEndMarkers = lines.filterNot {
            it.trim().equals("#EXT-X-ENDLIST", ignoreCase = true)
        }
        val content = withoutPrematureEndMarkers.joinToString("\n").trimEnd()
        if (content.isEmpty()) return body
        return "$content\n#EXT-X-ENDLIST\n"
    }
}
