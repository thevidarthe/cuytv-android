package com.cuytv.app

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import org.jsoup.Jsoup
import org.json.JSONObject
import java.net.URI

internal fun searchVerPelis(context: android.content.Context, query: String): List<Film> {
    val url = "https://verpelis.gratis/?s=" + java.net.URLEncoder.encode(query.trim(), "UTF-8")
    val response = download(context, url, 1024 * 1024, "verpelis.gratis", "text/html")
    return Jsoup.parse(response.body, response.uri.toString()).select("article").mapNotNull { card ->
        val link = card.selectFirst("a[href]")?.absUrl("href") ?: return@mapNotNull null
        if (!link.startsWith("https://verpelis.gratis/peliculas/")) return@mapNotNull null
        val img = card.selectFirst("img")
        val title = img?.attr("alt").orEmpty().ifBlank { card.selectFirst("h3")?.text().orEmpty() }
        if (title.isBlank()) return@mapNotNull null
        val id = java.security.MessageDigest.getInstance("SHA-256").digest(link.toByteArray())
            .take(12).joinToString("") { "%02x".format(it) }
        val poster = img?.absUrl("src").orEmpty().takeIf { it.startsWith("https://image.tmdb.org/t/p/") }.orEmpty()
        Film("cuytv-plugin-verpelis:$id", title, "Película", 0, "VerPelis", link, R.drawable.cuy_logo, poster = poster)
    }.distinctBy { it.id }
}
private data class Server(val api: String, val label: String)

private fun servers(html: String): List<Server> =
    Jsoup.parse(html).select("li[data-post][data-type=movie][data-nume]").mapNotNull {
        val post = it.attr("data-post")
        val n = it.attr("data-nume")
        if (!post.matches(Regex("[0-9]+")) || !n.matches(Regex("[0-9]+"))) return@mapNotNull null
        val label = it.selectFirst(".title")?.text().orEmpty()
        Server("https://verpelis.gratis/wp-json/dooplayer/v2/$post/movie/$n", label.ifBlank { "Servidor $n" })
    }.distinctBy { it.api }.take(16)

@Composable
internal fun VerPelisPlayer(film: Film, installed: Boolean, busy: Boolean, install: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var options by remember(film.id) { mutableStateOf(emptyList<Server>()) }
    var chosen by rememberSaveable(film.id) { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    var page by remember { mutableStateOf("") }
    var media by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(film.id, installed, chosen, attempt) {
        if (!installed) return@LaunchedEffect
        error = ""; media = ""; page = ""
        try {
            if (options.isEmpty()) options = withContext(Dispatchers.IO) {
                servers(download(context, film.url, 1024 * 1024, "verpelis.gratis", "text/html").body)
            }
            val server = options.getOrNull(chosen) ?: error("El proveedor no ofrece servidores para este título.")
            val (embed, stream) = withContext(Dispatchers.IO) {
                val data = JSONObject(download(context, server.api, 64 * 1024, "verpelis.gratis").body)
                val address = validHttpsUri(data.getString("embed_url")).toASCIIString()
                val result = PlaybackResolver.resolve(context, address, true)
                address to result.optJSONArray("streams")?.optJSONObject(0)?.optString("url").orEmpty()
            }
            media = stream
            page = embed
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = "Este servidor no respondió. Puedes volver a intentar o elegir otro." }
    }
    if (media.isNotBlank()) {
        PlayerScreen(film.copy(url = media), 0L, onBack, {})
        return
    }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("‹  Volver") }
            TextButton(onClick = {
                try {
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(film.url)).addCategory(android.content.Intent.CATEGORY_BROWSABLE))
                } catch (_: android.content.ActivityNotFoundException) { error = "No hay navegador disponible." }
            }) { Text("Abrir en el sitio") }
        }
        Text(film.title, style = MaterialTheme.typography.titleLarge)
        if (!installed) {
            Text("VerPelis necesita el resolver para abrir los servidores de esta película.")
            CuyButton("Instalar resolver", install, enabled = !busy)
            return@Column
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(options) { n, server -> FilterChip(chosen == n, { chosen = n }, label = { Text(server.label) }) }
        }
        when {
            error.isNotBlank() -> { Text(error); TextButton(onClick = { attempt++ }) { Text("Reintentar") } }
            page.isBlank() -> CircularProgressIndicator()
            else -> key(page) {
                AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webChromeClient = android.webkit.WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onReceivedError(view: WebView, request: WebResourceRequest, failure: android.webkit.WebResourceError) {
                                if (request.isForMainFrame) error = "No se pudo cargar este reproductor. Prueba otro servidor."
                            }
                            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                                if (request.isForMainFrame) error = "El servidor respondió con HTTP ${response.statusCode}."
                            }
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                request.url.scheme != "https" || (request.isForMainFrame && !request.isRedirect && !request.hasGesture() && request.url.host != URI(page).host)
                        }
                        loadUrl(page, mapOf("Referer" to film.url))
                    }
                }, onRelease = { it.stopLoading(); it.destroy() })
            }
        }
    }
}
