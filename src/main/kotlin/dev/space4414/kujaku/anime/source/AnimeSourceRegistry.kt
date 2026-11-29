package dev.space4414.kujaku.anime.source

/** Small registry used by consumers to discover installed source adapters. */
class AnimeSourceRegistry(sources: Iterable<AnimeSource> = emptyList()) {
    private val sourcesById = LinkedHashMap<String, AnimeSource>()

    init {
        sources.forEach(::register)
    }

    @Synchronized
    fun register(source: AnimeSource) {
        require(source.id.isNotBlank()) { "Source ID must not be blank" }
        require(source.baseUrl.startsWith("https://") || source.baseUrl.startsWith("http://")) {
            "Source base URL must be an absolute HTTP(S) URL"
        }
        sourcesById[source.id] = source
    }

    @Synchronized
    fun get(id: String): AnimeSource? = sourcesById[id]

    @Synchronized
    fun all(): List<AnimeSource> = sourcesById.values.toList()

    @Synchronized
    fun remove(id: String): AnimeSource? = sourcesById.remove(id)
}
