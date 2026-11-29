package com.space4414.kujaku.anime.sources.onetwothreeanime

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
    fun ignoresPagesWithoutPlayerIdentifiers() {
        assertNull(OneTwoThreeAnimeVideoResolver.parseInnerToken("<html><body>no token</body></html>"))
        assertNull(OneTwoThreeAnimeVideoResolver.parsePlayerDataId("<div id='other'></div>"))
    }
}
