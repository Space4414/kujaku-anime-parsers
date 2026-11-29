package com.space4414.kujaku.anime.sources.onetwothreeanime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OneTwoThreeAnimeHlsParserTest {
    @Test
    fun extractsRelativeAndAbsoluteVariantsWithQuality() {
        val playlist = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            360/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=1800000,RESOLUTION=1280x720
            https://cdn.example/video/720/index.m3u8
        """.trimIndent()

        val result = OneTwoThreeAnimeHlsParser.parseMasterPlaylist(
            playlist,
            "https://player.example/hls/master.m3u8",
            mapOf("Referer" to "https://player.example/"),
        )

        assertEquals(2, result.size)
        assertEquals("https://player.example/hls/360/index.m3u8", result[0].url)
        assertEquals("360p", result[0].quality)
        assertEquals("https://cdn.example/video/720/index.m3u8", result[1].url)
        assertEquals("720p", result[1].quality)
        assertEquals("https://player.example/", result[0].headers["Referer"])
    }

    @Test
    fun attachesSubtitleRenditionsToVariantsByGroup() {
        val playlist = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="English",LANGUAGE="en",URI="subs/en.vtt"
            #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="Japanese",LANGUAGE="ja",URI="../subs/ja.vtt"
            #EXT-X-STREAM-INF:BANDWIDTH=1800000,RESOLUTION=1280x720,SUBTITLES="subs"
            video/720.m3u8
        """.trimIndent()

        val result = OneTwoThreeAnimeHlsParser.parseMasterPlaylist(
            playlist, "https://cdn.example/master.m3u8"
        )

        assertEquals(1, result.size)
        assertEquals(
            listOf("https://cdn.example/subs/en.vtt", "https://cdn.example/../subs/ja.vtt".replace("/../", "/")),
            result.single().subtitles.map { it.url },
        )
        assertEquals(listOf("en", "ja"), result.single().subtitles.map { it.language })
    }

    @Test
    fun attachesExternalAudioRenditionsToVariantsByGroup() {
        val playlist = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="audio",NAME="Japanese",LANGUAGE="ja",DEFAULT=YES,AUTOSELECT=YES,URI="audio/ja.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="audio",NAME="English",LANGUAGE="en",URI="../audio/en.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=1800000,RESOLUTION=1280x720,AUDIO="audio"
            video/720.m3u8
        """.trimIndent()

        val result = OneTwoThreeAnimeHlsParser.parseMasterPlaylist(
            playlist, "https://cdn.example/master.m3u8"
        )

        assertEquals(
            listOf("https://cdn.example/audio/ja.m3u8", "https://cdn.example/audio/en.m3u8"),
            result.single().audioTracks.map { it.url },
        )
        assertEquals(listOf("ja", "en"), result.single().audioTracks.map { it.language })
    }

    @Test
    fun supportsQuotedNamesContainingCommas() {
        val playlist = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2400000,NAME="HD, 1080p",RESOLUTION=1920x1080
            hd.m3u8
        """.trimIndent()

        val result = OneTwoThreeAnimeHlsParser.parseMasterPlaylist(
            playlist,
            "https://cdn.example/master.m3u8",
        )

        assertEquals(1, result.size)
        assertEquals("HD, 1080p", result.single().quality)
    }

    @Test
    fun ignoresMediaPlaylistsAndInvalidVariantTargets() {
        val media = """
            #EXTM3U
            #EXT-X-TARGETDURATION:8
            #EXTINF:8,
            segment.ts
            #EXT-X-ENDLIST
        """.trimIndent()
        val invalid = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=100000
            javascript:alert(1)
        """.trimIndent()

        assertTrue(OneTwoThreeAnimeHlsParser.parseMasterPlaylist(
            media, "https://cdn.example/media.m3u8"
        ).isEmpty())
        assertTrue(OneTwoThreeAnimeHlsParser.parseMasterPlaylist(
            invalid, "https://cdn.example/master.m3u8"
        ).isEmpty())
    }
}
