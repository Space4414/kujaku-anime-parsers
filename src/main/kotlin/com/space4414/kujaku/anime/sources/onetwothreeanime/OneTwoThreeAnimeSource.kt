package com.space4414.kujaku.anime.sources.onetwothreeanime

import com.space4414.kujaku.anime.model.Anime
import com.space4414.kujaku.anime.model.AnimeDetails
import com.space4414.kujaku.anime.model.Episode
import com.space4414.kujaku.anime.model.SubtitleTrack
import com.space4414.kujaku.anime.model.VideoSource
import com.space4414.kujaku.anime.net.ParserHttpClient
import com.space4414.kujaku.anime.net.toHtmlDocument
import com.space4414.kujaku.anime.source.AnimeSource
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.jsoup.Jsoup

/**
 * Parser for the English 123Anime site.
 *
 * The domain is configurable because this site has changed mirrors. The default is the
 * currently advertised 123animehub.cc domain; callers can supply another verified mirror.
 */
class OneTwoThreeAnimeSource(
    override val baseUrl: String = DEFAULT_BASE_URL,
    private val http: ParserHttpClient = ParserHttpClient(),
) : AnimeSource {
    override val id: String = "onetwothreeanime"
    override val name: String = "123Anime"

    private val origin = baseUrl.trimEnd('/')
    private val headers: Map<String, String>
        get() = mapOf(
            "User-Agent" to USER_AGENT,
            "Referer" to "$origin/",
            "Accept-Language" to "en-US,en;q=0.9",
        )

    override suspend fun search(query: String, page: Int): List<Anime> {
        require(page >= 1) { "Page must be at least 1" }
        if (query.isBlank()) return emptyList()

        val url = "$origin/filter".toHttpUrl().newBuilder()
            .addQueryParameter("sort", "default")
            .addQueryParameter("keyword", query.trim())
            .apply { if (page > 1) addQueryParameter("page", page.toString()) }
            .build()
            .toString()

        val document = http.get(url, headers).toHtmlDocument()
        return OneTwoThreeAnimeParser.parseAnimeCards(document)
    }

    override suspend fun getDetails(anime: Anime): AnimeDetails {
        val document = http.get(resolveAnimeUrl(anime.url), headers).toHtmlDocument()
        return OneTwoThreeAnimeParser.parseDetails(document, anime)
    }

    override suspend fun getEpisodes(anime: Anime): List<Episode> {
        val slug = OneTwoThreeAnimeParser.slugFrom(anime.url)
        require(slug.isNotBlank()) { "Anime URL does not contain a source slug" }

        val url = "$origin/ajax/film/sv".toHttpUrl().newBuilder()
            .addQueryParameter("id", slug)
            .build()
            .toString()
        val body = http.get(url, headers).body
        check(body.trimStart().startsWith("{")) {
            "123Anime episode endpoint returned non-JSON for slug=$slug (length=${body.length})"
        }
        val payload = JSONObject(body)
        val html = payload.optString("html").takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("123Anime episode response contained no HTML for slug=$slug")
        return OneTwoThreeAnimeParser.parseEpisodes(html, anime.id).also { episodes ->
            check(episodes.isNotEmpty()) { "123Anime episode markup contained no episode links for slug=$slug (htmlLength=${html.length})" }
        }.map { episode ->
            val number = episode.number ?: return@map episode
            episode.copy(url = "$slug/$number")
        }
    }

    /**
     * Resolves the site's embed wrapper and its supported player API variants.
     * Unknown hosts and iframe-only pages are not treated as playable media.
     */
    override suspend fun getVideoSources(episode: Episode): List<VideoSource> {
        val parts = episode.url.trim('/').split('/')
        if (parts.size < 2) return emptyList()
        val animeSlug = parts.dropLast(1).joinToString("/")
        val episodeNumber = parts.last()

        val serverUrl = "$origin/ajax/film/sv".toHttpUrl().newBuilder()
            .addQueryParameter("id", animeSlug)
            .build()
            .toString()
        val serverHtml = runCatching {
            JSONObject(http.get(serverUrl, headers).body).optString("html")
        }.onFailure { if (it is java.util.concurrent.CancellationException) throw it }.getOrNull().orEmpty()

        val servers = OneTwoThreeAnimeParser.parseServerTabs(serverHtml)
        return servers.flatMap { (_, serverId) ->
            runCatching {
                val infoUrl = "$origin/ajax/episode/info".toHttpUrl().newBuilder()
                    .addQueryParameter("epr", "$animeSlug/$episodeNumber/$serverId")
                    .build()
                    .toString()
                val info = JSONObject(http.get(infoUrl, headers).body)
                val target = info.optString("target").takeIf(String::isNotBlank)
                    ?: return@runCatching emptyList()

                OneTwoThreeAnimeVideoResolver(http, headers).resolve(target)
            }.onFailure { if (it is java.util.concurrent.CancellationException) throw it }.getOrDefault(emptyList())
        }.distinctBy { it.url }
    }

    private fun resolveAnimeUrl(value: String): String =
        if (value.startsWith("http://") || value.startsWith("https://")) value
        else origin + "/" + value.trimStart('/')

    companion object {
        const val DEFAULT_BASE_URL = "https://123animehub.cc"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36"
    }
}

/** Pure HTML parsing helpers kept separate so markup changes can be regression-tested. */
internal object OneTwoThreeAnimeParser {
    fun parseAnimeCards(document: org.jsoup.nodes.Document): List<Anime> =
        document.select("div.film-list div.item, .film-list .item").mapNotNull { card ->
            val link = card.selectFirst("a.poster[href], a.thumb[href]") ?: return@mapNotNull null
            val href = link.attr("abs:href").ifBlank { link.attr("href") }
            if (href.isBlank()) return@mapNotNull null

            val image = link.selectFirst("img[data-src], img")
            val title = card.selectFirst("a.name")?.text()?.trim()
                ?.takeIf(String::isNotBlank)
                ?: image?.attr("alt")?.trim()?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val slug = slugFrom(href)
            Anime(
                id = slug,
                title = title,
                url = href,
                coverUrl = image?.let {
                    it.attr("abs:data-src").ifBlank { it.attr("abs:src") }
                }?.takeIf(String::isNotBlank),
            )
        }

    fun parseDetails(document: org.jsoup.nodes.Document, fallback: Anime): AnimeDetails {
        val title = document.selectFirst("h2.title, h1.title")?.text()?.trim()
            ?.takeIf(String::isNotBlank) ?: fallback.title
        val cover = document.selectFirst(".widget.info .thumb img")?.let {
            it.attr("abs:data-src").ifBlank { it.attr("abs:src") }
        }?.takeIf(String::isNotBlank)
            ?: document.selectFirst("meta[property=og:image]")?.attr("content")
                ?.takeIf(String::isNotBlank)
            ?: fallback.coverUrl

        val meta = document.selectFirst("dl.meta")
        fun metaValues(label: String): List<String> {
            val term = meta?.select("dt")?.firstOrNull {
                it.text().trim().equals(label, ignoreCase = true)
            } ?: return emptyList()
            val value = term.nextElementSibling() ?: return emptyList()
            val links = value.select("a").map { it.text().trim() }.filter(String::isNotBlank)
            return links.ifEmpty { listOf(value.text().trim()).filter(String::isNotBlank) }
        }

        val synopsis = document.selectFirst("div.desc")?.text()?.trim()
            ?.takeIf(String::isNotBlank)
        val genres = metaValues("Genre:")
        val status = metaValues("Status:").firstOrNull()
        val anime = fallback.copy(title = title, coverUrl = cover)
        return AnimeDetails(anime, synopsis, genres, status)
    }

    fun parseEpisodes(html: String, animeId: String): List<Episode> =
        Jsoup.parse(html).select("ul.episodes.range li a[data-id]").mapNotNull { element ->
            val sourceId = element.attr("data-id").trim()
            if (sourceId.isBlank()) return@mapNotNull null
            val label = element.text().trim().ifBlank { "Episode" }
            val number = Regex("""\d+(?:\.\d+)?""").find(label)?.value?.toDoubleOrNull()
            Episode(
                id = sourceId,
                animeId = animeId,
                title = if (label.startsWith("episode", true)) label else "Episode $label",
                url = sourceId,
                number = number,
            )
        }.reversed()

    fun parseServerTabs(html: String): List<Pair<String, String>> =
        Jsoup.parse(html).select("span.tab[data-name], .tab[data-name]").mapNotNull { tab ->
            val id = tab.attr("data-name").trim()
            if (id.isBlank()) null else tab.text().trim().ifBlank { id } to id
        }

    fun parseDirectMedia(body: String, finalUrl: String): List<VideoSource> {
        val document = Jsoup.parse(body, finalUrl)
        val urls = linkedSetOf<Pair<String, String?>>()
        document.select("video[src], video source[src], source[src]").forEach { element ->
            val url = element.attr("abs:src").ifBlank { element.attr("src") }
            if (isMediaUrl(url)) urls += url to element.attr("type").takeIf(String::isNotBlank)
        }

        val escapedMedia = Regex("""https?:\\?/\\?/[^\s"'<>]+?\.(?:m3u8|mp4)(?:\?[^\s"'<>]*)?""", RegexOption.IGNORE_CASE)
        val plainMedia = Regex("""https?://[^\s"'<>]+?\.(?:m3u8|mp4)(?:\?[^\s"'<>]*)?""", RegexOption.IGNORE_CASE)
        (plainMedia.findAll(body).map { it.value } + escapedMedia.findAll(body).map {
            it.value.replace("\\/", "/")
        }).forEach { candidate ->
            val cleaned = candidate.trimEnd(')', ']', ',', ';')
            if (isMediaUrl(cleaned)) urls += cleaned to null
        }

        val subtitles = parseSubtitleTracks(document)
        return urls.map { (url, mime) ->
            VideoSource(
                url = url,
                quality = Regex("""(?i)(\d{3,4}p)""").find(url)?.value,
                mimeType = mime ?: if (url.substringBefore('?').endsWith(".m3u8", true)) {
                    "application/vnd.apple.mpegurl"
                } else {
                    "video/mp4"
                },
                headers = mapOf("Referer" to finalUrl),
                subtitles = subtitles,
            )
        }
    }

    internal fun parseSubtitleTracks(document: org.jsoup.nodes.Document): List<SubtitleTrack> =
        document.select("track[kind=subtitles][src], track[kind=captions][src], track[kind=subtitle][src]").mapNotNull { track ->
            val url = track.attr("abs:src").ifBlank { track.attr("src") }
            if (url.isBlank() || (!url.startsWith("https://") && !url.startsWith("http://"))) return@mapNotNull null
            val format = url.substringBefore("?").substringAfterLast(".", "").takeIf(String::isNotBlank)
            val language = track.attr("srclang").ifBlank { track.attr("label") }.ifBlank { "Unknown" }
            SubtitleTrack(url, language, format)
        }.distinctBy { it.url }

    fun slugFrom(value: String): String {
        val path = runCatching { value.toHttpUrl().encodedPath }.getOrNull()
            ?: value.substringBefore('?').substringBefore('#')
        val normalized = path.trim('/')
        return if (normalized.startsWith("anime/")) normalized.removePrefix("anime/") else normalized
    }

    private fun isMediaUrl(value: String): Boolean {
        if (!value.startsWith("https://") && !value.startsWith("http://")) return false
        val path = value.substringBefore('?').substringBefore('#')
        return path.endsWith(".m3u8", ignoreCase = true) ||
            path.endsWith(".mp4", ignoreCase = true)
    }
}
