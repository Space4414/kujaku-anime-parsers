package com.space4414.kujaku.anime.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class HlsPlaylistRewriterTest {
    private val base = "https://cdn.example/path/master.m3u8"

    @Test
    fun rewritesRelativeAndAbsoluteUriLines() {
        val playlist = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1200000
            variants/720.m3u8
            #EXTINF:6,
            https://media.example/segment-1.ts?token=abc
        """.trimIndent()

        val result = HlsPlaylistRewriter.rewrite(playlist, base) { "https://proxy.example/r?url=$it" }

        assertEquals(
            """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1200000
            https://proxy.example/r?url=https://cdn.example/path/variants/720.m3u8
            #EXTINF:6,
            https://proxy.example/r?url=https://media.example/segment-1.ts?token=abc
            """.trimIndent(),
            result,
        )
    }

    @Test
    fun rewritesKeyMapAndSubtitleUriAttributes() {
        val playlist = """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="../keys/key.bin?token=1",IV=0x01
            #EXT-X-MAP:URI="init.mp4"
            #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="English, SDH",URI="subs/en.vtt"
        """.trimIndent()

        val result = HlsPlaylistRewriter.rewrite(playlist, base) { "proxy:$it" }

        assertEquals(
            """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="proxy:https://cdn.example/keys/key.bin?token=1",IV=0x01
            #EXT-X-MAP:URI="proxy:https://cdn.example/path/init.mp4"
            #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="English, SDH",URI="proxy:https://cdn.example/path/subs/en.vtt"
            """.trimIndent(),
            result,
        )
    }

    @Test
    fun rewritesLowLatencyAndIframeUriAttributes() {
        val playlist = """
            #EXT-X-I-FRAME-STREAM-INF:BANDWIDTH=200000,URI="iframe/index.m3u8"
            #EXT-X-PART:DURATION=0.5,URI="part-1.m4s"
            #EXT-X-PRELOAD-HINT:TYPE=PART,URI="part-2.m4s"
        """.trimIndent()

        val result = HlsPlaylistRewriter.rewrite(playlist, base) { "local://resource/${it.substringAfterLast('/')}" }

        assertEquals(
            """
            #EXT-X-I-FRAME-STREAM-INF:BANDWIDTH=200000,URI="local://resource/index.m3u8"
            #EXT-X-PART:DURATION=0.5,URI="local://resource/part-1.m4s"
            #EXT-X-PRELOAD-HINT:TYPE=PART,URI="local://resource/part-2.m4s"
            """.trimIndent(),
            result,
        )
    }

    @Test
    fun preservesNonHttpSchemesAndUnrelatedMetadata() {
        val playlist = """
            #EXTM3U
            #EXT-X-KEY:METHOD=SAMPLE-AES,URI="skd://license.example/key"
            #EXT-X-SESSION-DATA:DATA-ID="com.example.title",VALUE="A, B"
            segment.ts
        """.trimIndent()

        val result = HlsPlaylistRewriter.rewrite(playlist, base) { "proxy:$it" }

        assertEquals(
            """
            #EXTM3U
            #EXT-X-KEY:METHOD=SAMPLE-AES,URI="skd://license.example/key"
            #EXT-X-SESSION-DATA:DATA-ID="com.example.title",VALUE="A, B"
            proxy:https://cdn.example/path/segment.ts
            """.trimIndent(),
            result,
        )
    }

    @Test
    fun doesNotRewriteWhenBaseUrlIsInvalid() {
        val playlist = "#EXTM3U\nsegment.ts"
        assertEquals(playlist, HlsPlaylistRewriter.rewrite(playlist, "not a url") { "proxy:$it" })
    }
}
