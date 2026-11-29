package com.space4414.kujaku.anime.playback

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Rewrites every HTTP(S) resource reference in an HLS playlist through a caller-provided
 * URL mapper. The mapper can point resources at an app-owned playback proxy.
 *
 * This class deliberately does not implement a local HTTP server, fetch resources, or
 * decode host-specific obfuscation. Those responsibilities belong to the playback host.
 */
object HlsPlaylistRewriter {
    private val uriAttribute = Regex("""(?i)(\\bURI\\s*=\\s*)("([^"]*)"|([^,\\s]*))""")

    /**
     * Rewrites media/variant URI lines and URI attributes such as EXT-X-KEY, EXT-X-MAP,
     * EXT-X-MEDIA, EXT-X-I-FRAME-STREAM-INF, EXT-X-PART and EXT-X-PRELOAD-HINT.
     *
     * [rewriteUrl] receives an absolute HTTP(S) URL resolved against [playlistUrl].
     * Non-HTTP schemes (for example skd:// DRM identifiers), malformed references,
     * comments without URI attributes, and unrelated playlist metadata are preserved.
     */
    fun rewrite(
        playlistBody: String,
        playlistUrl: String,
        rewriteUrl: (absoluteUrl: String) -> String,
    ): String {
        val baseUrl = playlistUrl.toHttpUrlOrNull() ?: return playlistBody
        return playlistBody.lineSequence().joinToString("\n") { line ->
            rewriteUriLine(line, baseUrl, rewriteUrl)
        }
    }

    private fun rewriteUriLine(
        line: String,
        baseUrl: HttpUrl,
        rewriteUrl: (String) -> String,
    ): String {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return line

        if (!trimmed.startsWith("#")) {
            val rewritten = resolveHttpUrl(baseUrl, trimmed)?.let(rewriteUrl) ?: return line
            val prefixLength = line.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            val suffixStart = line.indexOfLast { !it.isWhitespace() }.let { if (it < 0) line.length else it + 1 }
            return line.substring(0, prefixLength) + rewritten + line.substring(suffixStart)
        }

        return uriAttribute.replace(line) { match ->
            val rawUri = match.groups[3]?.value ?: match.groups[4]?.value.orEmpty()
            val rewritten = resolveHttpUrl(baseUrl, rawUri)?.let(rewriteUrl) ?: return@replace match.value
            val originalValue = match.groups[2]?.value.orEmpty()
            val quote = if (originalValue.startsWith('"')) "\"" else ""
            match.groupValues[1] + quote + rewritten + quote
        }
    }

    private fun resolveHttpUrl(baseUrl: HttpUrl, reference: String): String? {
        val resolved = baseUrl.resolve(reference) ?: return null
        return resolved.takeIf { it.scheme == "http" || it.scheme == "https" }?.toString()
    }
}
