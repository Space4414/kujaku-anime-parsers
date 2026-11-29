package com.space4414.kujaku.anime.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class OneTwoThreeAnimeHlsTransformerTest {
    @Test
    fun decodesNumericUtf8PlaylistAndMovesPrematureEndMarkers() {
        val original = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXT-X-ENDLIST
            #EXTINF:6.0,
            segment-1.ts
            #EXT-X-ENDLIST
            #EXTINF:5.5,
            segment-2.ts
        """.trimIndent() + "\n"
        val encoded = original.toByteArray(Charsets.UTF_8)
            .joinToString("\n") { (it.toInt() and 0xff).toString() }

        val result = OneTwoThreeAnimeHlsTransformer.transformPlaylist(encoded)

        assertEquals(
            """
                #EXTM3U
                #EXT-X-TARGETDURATION:6
                #EXTINF:6.0,
                segment-1.ts
                #EXTINF:5.5,
                segment-2.ts
                #EXT-X-ENDLIST
            """.trimIndent() + "\n",
            result,
        )
    }

    @Test
    fun cleansPlainMediaPlaylistWithoutChangingSegmentReferences() {
        val playlist = """
            #EXTM3U
            #EXTINF:4.0,
            part-1.ts
            #EXT-X-ENDLIST
            #EXTINF:4.0,
            part-2.ts
        """.trimIndent()

        assertEquals(
            """
                #EXTM3U
                #EXTINF:4.0,
                part-1.ts
                #EXTINF:4.0,
                part-2.ts
                #EXT-X-ENDLIST
            """.trimIndent() + "\n",
            OneTwoThreeAnimeHlsTransformer.transformPlaylist(playlist),
        )
    }

    @Test
    fun leavesMasterPlaylistsAndNonNumericBodiesAlone() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            360/index.m3u8
        """.trimIndent()
        val nonNumeric = "not a playlist\n123\n256"

        assertEquals(master, OneTwoThreeAnimeHlsTransformer.transformPlaylist(master))
        assertEquals(nonNumeric, OneTwoThreeAnimeHlsTransformer.transformPlaylist(nonNumeric))
    }

    @Test
    fun rejectsNumericBytesThatDoNotDecodeToAnHlsPlaylist() {
        val invalid = "65\n66\n67"
        assertEquals(invalid, OneTwoThreeAnimeHlsTransformer.transformPlaylist(invalid))
    }

    @Test
    fun rejectsNumericPlaylistWithMalformedUtf8EvenWhenPrefixLooksValid() {
        val malformedBytes = "#EXTM3U\n#EXTINF:4.0,\nsegment.ts\n".toByteArray(Charsets.UTF_8) +
            byteArrayOf(0xFF.toByte())
        val encoded = malformedBytes.joinToString("\n") { (it.toInt() and 0xff).toString() }

        assertEquals(encoded, OneTwoThreeAnimeHlsTransformer.transformPlaylist(encoded))
    }

    @Test
    fun identifiesOnlyTheEchovideoPlayerOrigin() {
        assertEquals(true, OneTwoThreeAnimeHlsTransformer.isEchovideoOrigin("https://play2.echovideo.ru/"))
        assertEquals(false, OneTwoThreeAnimeHlsTransformer.isEchovideoOrigin("https://cdn.example/"))
        assertEquals(false, OneTwoThreeAnimeHlsTransformer.isEchovideoOrigin(null))
    }
}
