package com.space4414.kujaku.anime.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class HttpDocument(val finalUrl: String, val body: String, val headers: Map<String, List<String>>)

/** Shared OkHttp transport; blocking network calls run on Dispatchers.IO. */
class ParserHttpClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build(),
) {
    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): HttpDocument =
        withContext(Dispatchers.IO) {
            val requestBuilder = Request.Builder().url(url).get()
            headers.forEach { (name, value) -> requestBuilder.header(name, value) }
            client.newCall(requestBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw ParserHttpException(response.code, url, body)
                HttpDocument(response.request.url.toString(), body, response.headers.toMultimap())
            }
        }
}

class ParserHttpException(
    val statusCode: Int,
    val requestedUrl: String,
    val responseBody: String,
) : RuntimeException("HTTP " + statusCode + " while requesting " + requestedUrl)
