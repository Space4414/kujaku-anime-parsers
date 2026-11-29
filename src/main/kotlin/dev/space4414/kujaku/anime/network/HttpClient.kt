package dev.space4414.kujaku.anime.network

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

data class HttpResponse(
    val statusCode: Int,
    val body: String,
    val headers: Map<String, String>,
    val finalUrl: String,
) {
    val isSuccessful: Boolean
        get() = statusCode in 200..299
}

/** Replaceable transport so site adapters can be tested without real network calls. */
fun interface HttpClient {
    @Throws(IOException::class)
    fun get(url: String, headers: Map<String, String>): HttpResponse

    fun get(url: String): HttpResponse = get(url, emptyMap())
}

class OkHttpTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build(),
) : HttpClient {
    override fun get(url: String, headers: Map<String, String>): HttpResponse {
        val request = Request.Builder()
            .url(url)
            .apply { headers.forEach { (name, value) -> addHeader(name, value) } }
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            return HttpResponse(
                statusCode = response.code,
                body = responseBody,
                headers = response.headers.toMultimap().mapValues { (_, values) ->
                    values.joinToString(", ")
                },
                finalUrl = response.request.url.toString(),
            )
        }
    }
}
