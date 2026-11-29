package com.space4414.kujaku.anime.sources.onetwothreeanime

import com.space4414.kujaku.anime.model.SubtitleTrack
import com.space4414.kujaku.anime.model.VideoSource
import com.space4414.kujaku.anime.playback.OneTwoThreeAnimeHlsTransformer
import com.space4414.kujaku.anime.net.ParserHttpClient
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup

/**
 * Resolves 123Anime's embed-3 wrapper and the player endpoints currently observed on
 * its JW-style and legacy player pages. This is an independent implementation of the
 * public request/response protocol; it does not reuse third-party parser source code.
 */
internal class OneTwoThreeAnimeVideoResolver(
    private val http: ParserHttpClient,
    private val siteHeaders: Map<String, String>,
) {
    suspend fun resolve(target: String): List<VideoSource> {
        val embedUrl = resolveUrl(target) ?: return emptyList()
        val wrapper = runCatching {
            http.get(embedUrl.toString(), siteHeaders + ("Referer" to siteHeaders["Referer"].orEmpty()))
        }.onFailure { if (it is java.util.concurrent.CancellationException) throw it }.getOrNull() ?: return emptyList()

        val embedBase = embedUrl.newBuilder().encodedPath("/").query(null).fragment(null).build()
            .toString().trimEnd('/')
        val embedReferer = "$embedBase/"

        val token = parseInnerToken(wrapper.body)
        if (token.isNullOrBlank()) {
            val directSources = OneTwoThreeAnimeParser.parseDirectMedia(wrapper.body, wrapper.finalUrl)
                .map { it.copy(headers = playerHeaders(embedReferer)) }
            return expandHlsSources(directSources)
        }
        val playerUrl = "$embedBase/hs/$token"
        val requestHeaders = playerHeaders(embedBase)

        val jwPage = runCatching { http.get(playerUrl, requestHeaders).body }
            .onFailure { if (it is java.util.concurrent.CancellationException) throw it }
            .getOrNull().orEmpty()
        val jwSources = parsePlayerPage(jwPage, "$embedBase/hs/getSources_z", embedBase)
            .ifEmpty {
                parsePlayerPage(jwPage, "$embedBase/hs/getSources", embedBase)
            }
        if (jwSources.isNotEmpty()) return expandHlsSources(jwSources)

        val legacyUrl = "$playerUrl?pl_usn=1"
        val legacyPage = runCatching { http.get(legacyUrl, requestHeaders).body }.onFailure { if (it is java.util.concurrent.CancellationException) throw it }.getOrNull().orEmpty()
        val legacyPayload = Jsoup.parse(legacyPage).selectFirst("#sources")?.text().orEmpty()
        val legacySources = parseSourcePayload(legacyPayload, embedReferer)
        if (legacySources.isNotEmpty()) return expandHlsSources(legacySources)

        val alternatePlayerUrl = "$embedBase/sbv2/$token"
        val alternatePage = runCatching {
            http.get(alternatePlayerUrl, requestHeaders).body
        }.onFailure {
            if (it is java.util.concurrent.CancellationException) throw it
        }.getOrNull().orEmpty()
        val alternateSources = parsePlayerPage(
            alternatePage,
            "$embedBase/sbv2/getSources",
            embedBase,
        )
        if (alternateSources.isNotEmpty()) return expandHlsSources(alternateSources)

        val fallbackSources = OneTwoThreeAnimeParser.parseDirectMedia(
            jwPage.ifBlank { legacyPage.ifBlank { alternatePage } },
            playerUrl,
        ).map { it.copy(headers = playerHeaders(embedReferer)) }
        return expandHlsSources(fallbackSources)
    }

    private suspend fun parsePlayerPage(
        body: String,
        endpoint: String,
        embedBase: String,
    ): List<VideoSource> {
        val dataId = parsePlayerDataId(body) ?: return emptyList()
        val url = endpoint.toHttpUrl().newBuilder().addQueryParameter("id", dataId).build().toString()
        val response = runCatching {
            http.get(url, playerHeaders(embedBase))
        }.onFailure {
            if (it is java.util.concurrent.CancellationException) throw it
        }.getOrNull() ?: return emptyList()
        return parseSourcePayload(response.body, "$embedBase/")
    }

    private fun parseSourcePayload(body: String, referer: String): List<VideoSource> {
        if (body.isBlank()) return emptyList()
        val parsed = runCatching { JSONObject(body) }.getOrNull()
        val subtitles = parsed?.let { parseSubtitleTracks(it, referer) }.orEmpty()
        val sources = parsed?.opt("sources") ?: parsed?.opt("data") ?: parsed
        val urls = linkedSetOf<Pair<String, String?>>()

        fun addUrl(value: String, quality: String? = null) {
            val normalized = value.replace("\\/", "/").trim()
            if (isMediaUrl(normalized)) urls += normalized to quality
        }

        when (sources) {
            is String -> {
                val nested = runCatching { JSONObject(sources) }.getOrNull()
                if (nested != null) {
                    addUrl(nested.optString("file"))
                    addUrl(nested.optString("url"))
                } else {
                    addUrl(sources)
                }
            }
            is JSONArray -> {
                for (index in 0 until sources.length()) {
                    val item = sources.opt(index)
                    if (item is JSONObject) {
                        addUrl(item.optString("file"), item.optString("label").takeIf(String::isNotBlank))
                        addUrl(item.optString("url"), item.optString("label").takeIf(String::isNotBlank))
                        addUrl(item.optString("src"), item.optString("label").takeIf(String::isNotBlank))
                    } else if (item is String) {
                        addUrl(item)
                    }
                }
            }
            is JSONObject -> {
                addUrl(sources.optString("file"), sources.optString("label").takeIf(String::isNotBlank))
                addUrl(sources.optString("url"), sources.optString("label").takeIf(String::isNotBlank))
                addUrl(sources.optString("src"), sources.optString("label").takeIf(String::isNotBlank))
            }
        }

        if (urls.isEmpty()) {
            Regex("""https?://[^\s"'<>]+?\.(?:m3u8|mp4)(?:\?[^\s"'<>]*)?""", RegexOption.IGNORE_CASE)
                .findAll(body)
                .forEach { addUrl(it.value.trimEnd(',', ';', ')', ']')) }
        }

        return urls.map { (url, label) ->
            VideoSource(
                url = url,
                quality = label ?: Regex("""(?i)(\d{3,4}p)""").find(url)?.value,
                mimeType = if (url.substringBefore('?').endsWith(".m3u8", true)) {
                    "application/vnd.apple.mpegurl"
                } else {
                    "video/mp4"
                },
                headers = playerHeaders(referer),
                subtitles = subtitles,
            )
        }
    }


    /** Expands nested standard HLS master playlists while leaving media playlists intact. */
    private suspend fun expandHlsSources(sources: List<VideoSource>): List<VideoSource> {
        val visited = mutableSetOf<String>()

        suspend fun expand(items: List<VideoSource>, depth: Int): List<VideoSource> {
            val expanded = mutableListOf<VideoSource>()
            for (source in items) {
                if (!source.url.substringBefore('?').endsWith(".m3u8", true) || depth >= 3 ||
                    !visited.add(source.url)
                ) {
                    expanded += source
                    continue
                }
                val playlist = runCatching { http.get(source.url, source.headers).body }
                    .onFailure {
                        if (it is java.util.concurrent.CancellationException) throw it
                    }
                    .getOrNull()
                val variants = playlist?.let { body ->
                    val normalized = if (OneTwoThreeAnimeHlsTransformer.isEchovideoOrigin(source.headers["Origin"])) {
                        OneTwoThreeAnimeHlsTransformer.transformPlaylist(body)
                    } else {
                        body
                    }
                    OneTwoThreeAnimeHlsParser.parseMasterPlaylist(normalized, source.url, source.headers)
                }.orEmpty()
                if (variants.isEmpty()) {
                    expanded += source
                } else {
                    val inherited = variants.map { variant ->
                        variant.copy(subtitles = (source.subtitles + variant.subtitles).distinctBy { it.url })
                    }
                    expanded += expand(inherited, depth + 1)
                }
            }
            return expanded.distinctBy { it.url }
        }
        return expand(sources, 0)
    }

    internal fun parseSubtitleTracks(payload: JSONObject, referer: String): List<SubtitleTrack> {
        val tracks = payload.optJSONArray("tracks") ?: payload.optJSONArray("captions") ?: return emptyList()
        val base = referer.toHttpUrlOrNull() ?: return emptyList()
        val result = linkedMapOf<String, SubtitleTrack>()
        for (index in 0 until tracks.length()) {
            val item = tracks.optJSONObject(index) ?: continue
            val kind = item.optString("kind").ifBlank { item.optString("type") }
            if (kind.isNotBlank() && !kind.contains("subtitle", true) && !kind.contains("caption", true)) continue
            val rawUrl = sequenceOf("file", "url", "src").map { item.optString(it) }.firstOrNull { it.isNotBlank() } ?: continue
            val resolved = base.resolve(rawUrl)?.toString() ?: continue
            val parsedUrl = resolved.toHttpUrlOrNull() ?: continue
            if (parsedUrl.scheme != "http" && parsedUrl.scheme != "https") continue
            val format = parsedUrl.encodedPath.substringAfterLast(".", "").takeIf(String::isNotBlank)
            if (format != null && format.lowercase() !in setOf("vtt", "srt", "ass", "ssa", "ttml", "xml")) continue
            val language = sequenceOf("language", "srclang", "label", "name").map { item.optString(it) }.firstOrNull { it.isNotBlank() } ?: "Unknown"
            result.putIfAbsent(resolved, SubtitleTrack(resolved, language, format))
        }
        return result.values.toList()
    }

    private fun playerHeaders(referer: String): Map<String, String> {
        val parsedReferer = referer.toHttpUrlOrNull()
        val normalizedReferer = if (referer.endsWith("/")) referer else "$referer/"
        return buildMap {
            put("User-Agent", siteHeaders["User-Agent"] ?: DEFAULT_USER_AGENT)
            put("Referer", normalizedReferer)
            put("Accept", "*/*")
            parsedReferer?.let { put("Origin", "${it.scheme}://${it.host}") }
        }
    }

    private fun resolveUrl(value: String): HttpUrl? {
        value.toHttpUrlOrNull()?.let { return it }
        val siteOrigin = siteHeaders["Referer"]?.toHttpUrlOrNull() ?: return null
        return siteOrigin.resolve(value)
    }

    private fun isMediaUrl(value: String): Boolean {
        val url = value.toHttpUrlOrNull() ?: return false
        return url.encodedPath.endsWith(".m3u8", true) ||
            url.encodedPath.endsWith(".mp4", true)
    }

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36"

        internal fun parseInnerToken(html: String): String? =
            Regex("""var\s+zrpart2\s*=\s*['"]([A-Za-z0-9+/=]+)['"]""")
                .find(html)?.groupValues?.getOrNull(1)
                ?: Regex("""/hs/([A-Za-z0-9+/=]+)""")
                    .find(html)?.groupValues?.getOrNull(1)

        internal fun parsePlayerDataId(html: String): String? {
            val tag = Regex("""<[^>]*id=['"]mg-player['"][^>]*>""", RegexOption.IGNORE_CASE)
                .find(html)?.value
                ?: Regex("""<[^>]*data-id=['"][^'"]{10,}['"][^>]*id=['"]mg-player['"][^>]*>""", RegexOption.IGNORE_CASE)
                    .find(html)?.value
                ?: return null
            return Regex("""data-id=['"]([A-Za-z0-9+/=]{10,})['"]""", RegexOption.IGNORE_CASE)
                .find(tag)?.groupValues?.getOrNull(1)
        }
    }
}
