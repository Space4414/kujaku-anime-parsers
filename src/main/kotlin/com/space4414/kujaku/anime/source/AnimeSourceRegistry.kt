package com.space4414.kujaku.anime.source

import java.util.ServiceLoader

/** Providers let independently packaged parser modules contribute sources without app changes. */
interface AnimeSourceProvider {
    fun createSources(): Iterable<AnimeSource>
}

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

    companion object {
        /** Discover providers packaged on the runtime classpath (including Android library resources). */
        fun discover(classLoader: ClassLoader? = Thread.currentThread().contextClassLoader
            ?: AnimeSourceProvider::class.java.classLoader): AnimeSourceRegistry {
            val providers = ServiceLoader.load(AnimeSourceProvider::class.java, classLoader)
            return fromProviders(providers)
        }

        /** Build a registry from providers; exposed separately to keep discovery easy to test. */
        fun fromProviders(providers: Iterable<AnimeSourceProvider>): AnimeSourceRegistry {
            val registry = AnimeSourceRegistry()
            providers.forEach { provider ->
                provider.createSources().forEach(registry::register)
            }
            return registry
        }
    }
}
