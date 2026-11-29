package com.space4414.kujaku.anime.source

import com.space4414.kujaku.anime.model.*
import com.space4414.kujaku.anime.sources.onetwothreeanime.OneTwoThreeAnimeSourceProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class AnimeSourceRegistryTest {
    private class FakeSource(
        override val id: String = "test",
        override val name: String = "Test source",
        override val baseUrl: String = "https://example.org",
    ) : AnimeSource {
        override suspend fun search(query: String, page: Int) = emptyList<Anime>()
        override suspend fun getDetails(anime: Anime) = AnimeDetails(anime)
        override suspend fun getEpisodes(anime: Anime) = emptyList<Episode>()
        override suspend fun getVideoSources(episode: Episode) = emptyList<VideoSource>()
    }

    @Test fun registersAndRetrievesSourcesById() {
        val source = FakeSource()
        val registry = AnimeSourceRegistry(listOf(source))
        assertSame(source, registry.get("test"))
        assertEquals(listOf(source), registry.all())
        assertNull(registry.get("missing"))
    }

    @Test fun rejectsDuplicateIds() {
        val registry = AnimeSourceRegistry(listOf(FakeSource()))
        assertFailsWith<IllegalArgumentException> { registry.register(FakeSource(name = "Another source")) }
    }

    @Test fun createsRegistryFromProviders() {
        val registry = AnimeSourceRegistry.fromProviders(listOf(OneTwoThreeAnimeSourceProvider()))
        assertEquals(listOf("onetwothreeanime"), registry.all().map { it.id })
    }

    @Test fun discoversBuiltInProvidersFromServiceMetadata() {
        val registry = AnimeSourceRegistry.discover()
        assertEquals("123Anime", registry.get("onetwothreeanime")?.name)
    }

    @Test fun rejectsBlankIds() {
        assertFailsWith<IllegalArgumentException> { AnimeSourceRegistry(listOf(FakeSource(id = " "))) }
    }
}
