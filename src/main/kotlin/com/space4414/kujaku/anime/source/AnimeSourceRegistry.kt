package com.space4414.kujaku.anime.source

/** Registry used by Kujaku to discover and select installed parsers. */
class AnimeSourceRegistry(sources: Iterable<AnimeSource> = emptyList()) {
    private val registered = linkedMapOf<String, AnimeSource>()
    init { sources.forEach(::register) }
    fun register(source: AnimeSource) {
        require(source.id.isNotBlank()) { "Anime source ID must not be blank" }
        require(source.name.isNotBlank()) { "Anime source name must not be blank" }
        require(source.baseUrl.isNotBlank()) { "Anime source base URL must not be blank" }
        require(source.id !in registered) { "Anime source ID '" + source.id + "' is already registered" }
        registered[source.id] = source
    }
    fun get(id: String): AnimeSource? = registered[id]
    fun all(): List<AnimeSource> = registered.values.toList()
}
