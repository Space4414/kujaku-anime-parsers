package com.space4414.kujaku.anime.net

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Parse HTML and resolve relative links against the final response URL. */
fun HttpDocument.toHtmlDocument(): Document = Jsoup.parse(body, finalUrl)
