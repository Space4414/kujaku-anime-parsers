package com.space4414.kujaku.anime.sources.onetwothreeanime

import com.space4414.kujaku.anime.net.ParserHttpClient
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OneTwoThreeAnimeVideoResolverTest {
    @Test
    fun extractsEmbedWrapperToken() {
        val html = """<script>var zrpart2 = 'AbCdEf0123+/=';</script>"""
        assertEquals("AbCdEf0123+/=", OneTwoThreeAnimeVideoResolver.parseInnerToken(html))
    }

    @Test
    fun extractsFallbackHsToken() {
        val html = """<script>var player = `/hs/FallbackToken123=`;</script>"""
        assertEquals("FallbackToken123=", OneTwoThreeAnimeVideoResolver.parseInnerToken(html))
    }

    @Test
    fun extractsPlayerDataIdWhenIdAttributeComesFirst() {
        val html = """<div id="mg-player" data-id="abcdefghijk123"></div>"""
        assertEquals("abcdefghijk123", OneTwoThreeAnimeVideoResolver.parsePlayerDataId(html))
    }

    @Test
    fun extractsPlayerDataIdWhenDataIdAttributeComesFirst() {
        val html = """<div data-id="abcdefghijk123" class="player" id="mg-player"></div>"""
        assertEquals("abcdefghijk123", OneTwoThreeAnimeVideoResolver.parsePlayerDataId(html))
    }

    @Test
    fun extractsSubtitleTracksFromPlayerApiPayload() {
        val resolver = OneTwoThreeAnimeVideoResolver(
            ParserHttpClient(),
            mapOf("Referer" to "https://player.example/watch"),
        )
        val payload = JSONObject(
            """
            {
              "tracks": [
                {"file": "/subtitles/en.vtt", "kind": "captions", "label": "English"},
                {"url": "https://cdn.example/ja.srt", "kind": "subtitles", "language": "Japanese"},
                {"file": "https://cdn.example/poster.jpg", "kind": "thumbnail"}
              ]
            }
            """.trimIndent()
        )

        val tracks = resolver.parseSubtitleTracks(payload, "https://player.example/hs/token")

        assertEquals(2, tracks.size)
        assertEquals("https://player.example/subtitles/en.vtt", tracks[0].url)
        assertEquals("English", tracks[0].language)
        assertEquals("vtt", tracks[0].format)
        assertEquals("Japanese", tracks[1].language)
        assertEquals("srt", tracks[1].format)
    }

    @Test
    fun ignoresPagesWithoutPlayerIdentifiers() {
        assertNull(OneTwoThreeAnimeVideoResolver.parseInnerToken("<html><body>no token</body></html>"))
        assertNull(OneTwoThreeAnimeVideoResolver.parsePlayerDataId("<div id='other'></div>"))
    }
}
