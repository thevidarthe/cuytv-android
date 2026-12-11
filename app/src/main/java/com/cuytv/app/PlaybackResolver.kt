package com.cuytv.app

import android.content.Context
import android.os.Looper
import java.net.URI
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup

internal object PlaybackResolver {
    @Volatile var installed = false

    fun resolve(context: Context, address: String, allowPage: Boolean): JSONObject {
        val uri = runCatching { validHttpsUri(address.trim()) }.getOrNull()
            ?: return failure("invalid_url")
        val direct = directFilm(uri.toString())
        if (direct != null) return streams(listOf(direct.url))
        if (!allowPage || Looper.myLooper() == Looper.getMainLooper()) return failure("needs_browser")
        val links = runCatching {
            val page = download(context, uri.toASCIIString(), 512 * 1024, exactHost = uri.host, accept = "text/html")
            htmlSources(page.body, page.uri)
        }.getOrDefault(emptyList())
        return if (links.isEmpty()) failure("needs_browser") else streams(links)
    }

    internal fun htmlSources(html: String, base: URI): List<String> {
        val page = Jsoup.parse(html, base.toASCIIString())
        val published = page.select("meta[property=og:video], meta[property=og:video:url], meta[property=og:video:secure_url], meta[property=og:audio]").map { it.absUrl("content") }
        return (page.select("video[src], audio[src], video source[src], audio source[src]").map { it.absUrl("src") } + published)
            .mapNotNull { supportedMedia(it)?.toASCIIString() }.distinct().take(16)
    }

    private fun streams(urls: List<String>) = JSONObject().put("streams", JSONArray(urls.map { url ->
        val kind = when (URI(url).path.substringAfterLast('.').lowercase()) {
            "m3u8" -> "hls"
            "mpd" -> "dash"
            else -> "file"
        }
        JSONObject().put("url", url).put("kind", kind)
    }))

    private fun failure(code: String) = JSONObject().put("streams", JSONArray()).put("error", code)
}
