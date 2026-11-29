package dev.space4414.kujaku.anime.source

import dev.space4414.kujaku.anime.model.Anime
import dev.space4414.kujaku.anime.model.Episode
import dev.space4414.kujaku.anime.model.VideoSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class AnimeSourceRegistryTest {
    private class FakeSource(
        override val id: String = "sample",
        override val baseUrl: String = "https://example.org",
    ) : AnimeSource {
        override val name = "Sample"
        override fun search(query: String, page: Int) = AnimePage<Anime>(emptyList(), page, false)
        override fun getDetails(anime: Anime) = anime
        override fun getEpisodes(anime: Anime): List<Episode> = emptyList()
        override fun getVideoSources(episode: Episode): List<VideoSource> = emptyList()
    }

    @Test
    fun registersAndRetrievesSource() {
        val source = FakeSource()
        val registry = AnimeSourceRegistry(listOf(source))

        assertSame(source, registry.get("sample"))
        assertEquals(listOf(source), registry.all())
    }

    @Test
    fun registeringSameIdReplacesPreviousSource() {
        val registry = AnimeSourceRegistry()
        val original = FakeSource()
        val replacement = FakeSource(baseUrl = "https://mirror.example.org")

        registry.register(original)
        registry.register(replacement)

        assertSame(replacement, registry.get("sample"))
        assertEquals(1, registry.all().size)
    }

    @Test
    fun removesSource() {
        val registry = AnimeSourceRegistry(listOf(FakeSource()))

        assertEquals("sample", registry.remove("sample")?.id)
        assertNull(registry.get("sample"))
    }
}
