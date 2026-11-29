package com.space4414.kujaku.anime.sources.onetwothreeanime

import com.space4414.kujaku.anime.model.Anime
import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OneTwoThreeAnimeParserTest {
    @Test
    fun parsesSearchCardsAndLazyLoadedCovers() {
        val document = Jsoup.parse(
            """
            <div class="film-list">
              <div class="item">
                <a class="poster" href="/anime/sample-show">
                  <img data-src="/images/sample.jpg" alt="Sample Show">
                </a>
                <a class="name">Sample Show</a>
              </div>
            </div>
            """.trimIndent(),
            "https://123animehub.cc/filter",
        )

        val result = OneTwoThreeAnimeParser.parseAnimeCards(document)

        assertEquals(1, result.size)
        assertEquals("sample-show", result.single().id)
        assertEquals("Sample Show", result.single().title)
        assertEquals("https://123animehub.cc/images/sample.jpg", result.single().coverUrl)
    }

    @Test
    fun parsesDetailsAndMetadata() {
        val document = Jsoup.parse(
            """
            <h1 class="title">Updated Title</h1>
            <div class="desc">A short synopsis.</div>
            <dl class="meta">
              <dt>Genre:</dt><dd><a>Action</a><a>Drama</a></dd>
              <dt>Status:</dt><dd>Ongoing</dd>
            </dl>
            """.trimIndent(),
            "https://123animehub.cc/anime/sample",
        )

        val result = OneTwoThreeAnimeParser.parseDetails(
            document,
            Anime("sample", "Old title", "https://123animehub.cc/anime/sample"),
        )

        assertEquals("Updated Title", result.anime.title)
        assertEquals("A short synopsis.", result.synopsis)
        assertEquals(listOf("Action", "Drama"), result.genres)
        assertEquals("Ongoing", result.status)
    }

    @Test
    fun parsesEpisodesAndKeepsSourceEpisodeIds() {
        val html = """
            <ul class="episodes range">
              <li><a data-id="sample/1">1</a></li>
              <li><a data-id="sample/2.5">2.5</a></li>
            </ul>
        """.trimIndent()

        val result = OneTwoThreeAnimeParser.parseEpisodes(html, "sample")

        assertEquals(listOf("sample/2.5", "sample/1"), result.map { it.id })
        assertEquals(listOf(2.5, 1.0), result.map { it.number })
        assertTrue(result.all { it.animeId == "sample" })
    }

    @Test
    fun parsesServerTabIdentifiers() {
        val html = """
            <span class="tab" data-name="server-a">Server A</span>
            <span class="tab" data-name="server-b">Server B</span>
        """.trimIndent()

        assertEquals(
            listOf("Server A" to "server-a", "Server B" to "server-b"),
            OneTwoThreeAnimeParser.parseServerTabs(html),
        )
    }

    @Test
    fun extractsDirectHlsAndMp4SourcesButNotPlayerIframes() {
        val body = """
            <video><source src="/media/episode.m3u8" type="application/x-mpegURL"></video>
            <iframe src="https://player.example/embed/123"></iframe>
            <script>var backup = "https://cdn.example/video-720p.mp4";</script>
        """.trimIndent()

        val result = OneTwoThreeAnimeParser.parseDirectMedia(
            body,
            "https://player.example/watch",
        )

        assertEquals(2, result.size)
        assertTrue(result.any { it.url == "https://player.example/media/episode.m3u8" })
        assertTrue(result.any { it.url == "https://cdn.example/video-720p.mp4" })
        assertFalse(result.any { it.url.contains("/embed/") })
    }

    @Test
    fun extractsSubtitleTracksFromDirectPlayerHtml() {
        val document = Jsoup.parse(
            """
            <video>
              <track kind="subtitles" src="/captions/en.vtt" srclang="en" label="English">
              <track kind="captions" src="https://cdn.example/ja.srt" srclang="ja">
              <track kind="metadata" src="/metadata.json">
            </video>
            """.trimIndent(),
            "https://player.example/watch",
        )

        val tracks = OneTwoThreeAnimeParser.parseSubtitleTracks(document)

        assertEquals(2, tracks.size)
        assertEquals("https://player.example/captions/en.vtt", tracks[0].url)
        assertEquals("en", tracks[0].language)
        assertEquals("https://cdn.example/ja.srt", tracks[1].url)
        assertEquals("ja", tracks[1].language)
    }

    @Test
    fun extractsSlugFromAnimeAndEpisodePaths() {
        assertEquals("sample-show", OneTwoThreeAnimeParser.slugFrom("https://123animehub.cc/anime/sample-show"))
        assertEquals("sample-show/4", OneTwoThreeAnimeParser.slugFrom("sample-show/4"))
    }
}
