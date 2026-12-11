package com.cuytv.app

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import okhttp3.Request
import java.net.URI
import java.security.MessageDigest

private const val CHANNEL_URL =
    "https://raw.githubusercontent.com/thevidarthe/cuytv-plugins/main/channel/"
private const val CHANNEL_API =
    "https://api.github.com/repos/thevidarthe/cuytv-plugins/contents/channel/"
private const val CHANNEL_LIMIT = 1024 * 1024

internal data class InstalledExtension(
    val extension: Extension,
    val endpoint: String = "",
    val items: List<Film> = emptyList()
)

internal data class ExtensionStoreState(
    val available: List<Extension> = emptyList(),
    val installed: Map<ExtensionKind, InstalledExtension> = emptyMap(),
    val busy: Boolean = false,
    val status: String? = null
) {
    val films: List<Film> get() = installed.values.flatMap { it.items }
}

internal class ExtensionStoreModel(app: Application) : AndroidViewModel(app) {
    private val storage = ExtensionStorage(app)
    private val mutableState = MutableStateFlow(ExtensionStoreState())
    val state = mutableState.asStateFlow()
    private var checked = false

    init {
        operation { storage.read() }
    }

    fun checkWhenOpened() {
        if (!checked) refresh()
    }

    fun refresh() = operation {
        val refreshId = System.currentTimeMillis()
        val official = downloadIndex("android-v3.json", refreshId)
        val community = try {
            downloadIndex("android-community-v5.json", refreshId)
        } catch (_: java.io.IOException) {
            null
        }
        storage.refresh(official, community)
    }.also { if (it) checked = true }

    private fun downloadIndex(filename: String, refreshId: Long): String = try {
        download(getApplication<Application>(), "$CHANNEL_API$filename?ref=main&check=$refreshId", CHANNEL_LIMIT,
            exactHost = "api.github.com", accept = "application/vnd.github.raw+json").body
    } catch (_: java.io.IOException) {
        download(getApplication<Application>(), "$CHANNEL_URL$filename?check=$refreshId", CHANNEL_LIMIT, exactHost = "raw.githubusercontent.com").body
    }

    fun install(kind: ExtensionKind) = operation { storage.install(kind) }

    fun remove(kind: ExtensionKind) = operation { storage.remove(kind) }

    fun loadIncludedCollection(kind: ExtensionKind) = operation { storage.loadIncludedCollection(kind) }

    fun importCatalog(kind: ExtensionKind, endpoint: String) = operation {
        val address = endpoint.trim()
        val accept = if (kind == ExtensionKind.OWN_SERVER) {
            "application/json, audio/x-mpegurl, application/x-mpegURL, text/plain, */*;q=0.1"
        } else "application/json"
        val content = download(getApplication<Application>(), address, 512 * 1024, accept = accept)
        val text = content.body.trim().removePrefix("\uFEFF")
        val catalog = if (kind == ExtensionKind.OWN_SERVER && text.startsWith("#EXTM3U")) {
            playlistCatalog(text, content.uri)
        } else JSONObject(text)
        storage.importCatalog(kind, address, catalog)
    }

    fun importPlaylist(source: Uri) = operation {
        val context = getApplication<Application>()
        val text = context.contentResolver.openInputStream(source)?.use { it.readTextWithin(512 * 1024) }
            ?: error("No se pudo abrir la lista M3U.")
        storage.importCatalog(ExtensionKind.OWN_SERVER, "", playlistCatalog(text))
    }

    private fun operation(work: () -> ExtensionStoreState): Boolean {
        if (mutableState.value.busy) return false
        mutableState.value = mutableState.value.copy(busy = true, status = null)
        viewModelScope.launch {
            try {
                mutableState.value = withContext(Dispatchers.IO) { work() }
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (error: Exception) {
                mutableState.value = mutableState.value.copy(
                    busy = false,
                    status = when (error) {
                        is java.io.IOException -> "No se pudo conectar. Revisa la conexión y vuelve a intentar."
                        else -> if (error is IllegalArgumentException || error is IllegalStateException) {
                            error.message ?: "No se pudo validar el plugin."
                        } else {
                            "No se pudo validar el plugin o el catálogo."
                        }
                    }
                )
            }
        }
        return true
    }
}

private fun playlistCatalog(text: String, origin: URI? = null): JSONObject {
    val items = LivePlaylist.read(text.trim(), origin).map { channel ->
        JSONObject().put("id", channel.id).put("title", channel.title)
            .put("kind", if (channel.radio) "radio" else "channel")
            .put("videoUrl", channel.address).put("genres", JSONArray(listOf(channel.group)))
    }
    return JSONObject().put("items", JSONArray(items))
}

private class ExtensionStorage(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "extensions-v1.json"))
    private val publicKey by lazy { context.assets.open("android-channel-key.der").use { it.readBytes() } }
    private val bundledChannel by lazy {
        context.assets.open("bundled-store-index.json").bufferedReader().use {
            ExtensionChannel.read(it.readText(), publicKey)
        }
    }
    private val bundledCommunity by lazy {
        context.assets.open("bundled-community-index.json").bufferedReader().use {
            ExtensionChannel.read(it.readText(), publicKey)
        }
    }
    private val collections by lazy {
        context.assets.open("bundled-store-collections.json").bufferedReader().use {
            JSONObject(it.readText())
        }
    }

    fun read() = state(readJson())

    fun refresh(official: String, community: String?): ExtensionStoreState {
        val data = readJson()
        saveIndex(data, "index", official, bundledChannel, communityOnly = false)
        if (community != null) saveIndex(data, "communityIndexV5", community, bundledCommunity, communityOnly = true)
        return write(data, if (community != null) "Índices actualizados."
            else "Índice oficial actualizado. No se pudo consultar Comunidad.")
    }

    private fun saveIndex(data: JSONObject, field: String, envelope: String, bundled: ExtensionChannel,
                          communityOnly: Boolean) {
        val next = ExtensionChannel.read(envelope, publicKey)
        require(next.extensions.all { it.kind.community == communityOnly }) { "El índice contiene plugins de otro canal." }
        val previous = channel(data, field, bundled)
        require(next.revision >= previous.revision) { "El índice recibido es anterior al guardado." }
        require(next.revision != previous.revision || next == previous) {
            "El índice cambió sin incrementar su revisión."
        }
        data.put(field, envelope)
    }

    fun install(kind: ExtensionKind): ExtensionStoreState {
        val data = readJson()
        val extension = available(data).find { it.kind == kind } ?: error("Plugin fuera del índice.")
        val installed = installedJson(data)
        val old = installed.optJSONObject(kind.id)
        if (old != null) {
            val previous = Extension.parse(old.getJSONObject("extension"))
            require(extension.version >= previous.version) { "No se puede instalar una versión anterior." }
            if (extension.version == previous.version) return state(data)
        }
        val entry = old ?: JSONObject()
        if (extension.catalogSha256 != null && entry.optString("endpoint").isBlank()) {
            val (items, origin) = downloadCollection(extension)
            entry.put("items", items).put("collectionOrigin", origin)
        } else if (old == null) {
            collections.optJSONArray(kind.id)?.let { entry.put("items", it) }
        }
        installed.put(kind.id, entry.put("extension", extension.json()))
        return write(data, if (old == null) "${extension.name} se instaló." else "${extension.name} se actualizó.")
    }

    private fun downloadCollection(extension: Extension): Pair<JSONArray, String> {
        val path = "catalogs/${extension.kind.id}/${extension.version}.json"
        val (bytes, origin) = try {
            download(context, "$CHANNEL_URL$path", 512 * 1024, exactHost = "raw.githubusercontent.com").bytes to "github"
        } catch (error: java.io.IOException) {
            try {
                context.assets.open("community-$path").use { it.readBytesWithin(512 * 1024) } to "bundled"
            } catch (_: FileNotFoundException) {
                throw error
            }
        }
        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        require(actual == extension.catalogSha256) { "La huella del catálogo no coincide." }
        return validatedItems(extension, JSONObject(bytes.toString(Charsets.UTF_8))) to origin
    }

    fun remove(kind: ExtensionKind): ExtensionStoreState {
        val data = readJson()
        installedJson(data).remove(kind.id)
        return write(data, "Plugin quitado.")
    }

    fun loadIncludedCollection(kind: ExtensionKind): ExtensionStoreState {
        val data = readJson()
        val installed = installedJson(data).optJSONObject(kind.id) ?: error("Instala primero el plugin.")
        require((installed.optJSONArray("items")?.length() ?: 0) == 0) {
            "Ya hay una biblioteca guardada en este plugin."
        }
        val extension = Extension.parse(installed.getJSONObject("extension"))
        if (extension.catalogSha256 != null) {
            val (items, origin) = downloadCollection(extension)
            installed.put("items", items).put("collectionOrigin", origin)
            return write(data, "Biblioteca cargada.")
        }
        val entries = collections.optJSONArray(kind.id) ?: error("Este plugin requiere una fuente propia.")
        return importCatalog(kind, "", JSONObject().put("items", entries))
    }

    fun importCatalog(kind: ExtensionKind, address: String, catalog: JSONObject): ExtensionStoreState {
        val data = readJson()
        val item = installedJson(data).optJSONObject(kind.id) ?: error("Instala primero el plugin.")
        val extension = Extension.parse(item.getJSONObject("extension"))
        val accepted = validatedItems(extension, catalog)
        item.put("endpoint", address).put("items", accepted)
        return write(data, "Catálogo importado. Entradas disponibles ${accepted.length()}.")
    }

    private fun validatedItems(extension: Extension, catalog: JSONObject): JSONArray {
        val entries = catalog.getJSONArray("items")
        require(entries.length() <= 500) { "El catálogo admite hasta 500 entradas." }
        val accepted = JSONArray()
        val ids = mutableSetOf<String>()
        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index) ?: continue
            val film = externalFilm(extension, entry) ?: continue
            if (ids.add(film.id)) accepted.put(entry)
        }
        require(accepted.length() > 0) { "El catálogo no contiene medios compatibles." }
        return accepted
    }

    private fun channel(data: JSONObject, field: String, bundled: ExtensionChannel): ExtensionChannel =
        data.optString(field).takeIf(String::isNotBlank)?.let { ExtensionChannel.read(it, publicKey) }
            ?.takeIf { it.revision >= bundled.revision } ?: bundled

    private fun available(data: JSONObject): List<Extension> =
        channel(data, "index", bundledChannel).extensions +
            channel(data, "communityIndexV5", bundledCommunity).extensions

    private fun state(data: JSONObject, status: String? = null): ExtensionStoreState {
        val installed = installedJson(data)
        val extensions = buildMap {
            for (id in installed.keys()) {
                val entry = installed.optJSONObject(id) ?: continue
                val metadata = Extension.parse(entry.getJSONObject("extension"))
                val rawItems = entry.optJSONArray("items") ?: JSONArray()
                val items = (0 until rawItems.length()).mapNotNull { index ->
                    rawItems.optJSONObject(index)?.let { externalFilm(metadata, it) }
                }
                put(metadata.kind, InstalledExtension(metadata, entry.optString("endpoint"), items))
            }
        }
        PlaybackResolver.installed = extensions.containsKey(ExtensionKind.RESOLVER)
        return ExtensionStoreState(available(data), extensions, status = status)
    }

    private fun installedJson(data: JSONObject): JSONObject =
        data.optJSONObject("installed") ?: JSONObject().also { data.put("installed", it) }

    private fun readJson(): JSONObject = try {
        JSONObject(file.readFully().toString(Charsets.UTF_8))
    } catch (_: FileNotFoundException) {
        JSONObject()
    }

    private fun write(data: JSONObject, status: String): ExtensionStoreState {
        val next = state(data, status)
        val output = file.startWrite()
        try {
            output.write(data.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
        return next
    }
}

private fun externalFilm(extension: Extension, item: JSONObject): Film? {
    val kind = extension.kind
    val id = item.optString("id")
    val title = item.optString("title")
    if (!id.matches(Regex("""[A-Za-z0-9_-]{1,80}""")) || title.isBlank()) return null
    val mediaKind = item.optString("kind")
    val address = item.optString("videoUrl")
    val live = mediaKind == "channel" || mediaKind == "radio"
    val verpelis = kind.wireName == "verpelis"
    val uri = if (live || verpelis) runCatching { validHttpsUri(address) }.getOrNull() else supportedMedia(address)
    if (uri == null) return null
    when (kind) {
        ExtensionKind.ARCHIVE_VIDEO, ExtensionKind.DOCUMENTARIES ->
            if (mediaKind != "movie" || !fromArchive(uri, item, extension.licenses)) return null
        ExtensionKind.ARCHIVE_AUDIO, ExtensionKind.BIBLE_AUDIO, ExtensionKind.CULTURE_AUDIO ->
            if (mediaKind != "audio" || !fromArchive(uri, item, extension.licenses)) return null
        ExtensionKind.PUBLIC_RADIO ->
            if (mediaKind != "radio" || uri.host != "streaming.rtvc.gov.co") return null
        ExtensionKind.VAMPI_TV, ExtensionKind.PREMIUM_TV ->
            if (mediaKind != "channel" || !uri.path.orEmpty().endsWith(".m3u8", ignoreCase = true)) return null
        ExtensionKind.PUBLIC_TELEVISION ->
            if (mediaKind != "channel" || uri.host != "streaming.rtvc.gov.co") return null
        ExtensionKind.OWN_SERVER -> if (mediaKind !in setOf("audio", "movie", "channel", "radio")) return null
        ExtensionKind.RESOLVER -> return null
        else -> when (kind.wireName) {
            "verpelis" -> if (mediaKind != "movie" || uri.host != "verpelis.gratis" || !uri.path.startsWith("/peliculas/")) return null
            "worldBroadcast" -> if (!live) return null
            "liveCatalog" -> if (mediaKind != "channel" || !uri.path.orEmpty().endsWith(".m3u8", true)) return null
            else -> return null
        }
    }
    val credit = item.optString("credit")
    val license = item.optString("license")
    val description = listOf(item.optString("overview"), credit, license).filter(String::isNotBlank).joinToString(" · ")
    return Film("${kind.id}:$id", title.take(120), item.optJSONArray("genres")?.optString(0)
        ?.takeIf(String::isNotBlank) ?: when (mediaKind) {
            "radio" -> "Radio"
            "channel" -> "TV en vivo"
            "audio" -> "Audio"
            else -> "Video"
        },
        item.optInt("year"), description.take(500), uri.toASCIIString(), R.drawable.cuy_logo,
        live = live, radio = mediaKind == "radio", audio = mediaKind == "audio",
        poster = item.optString("poster").takeIf { it.matches(Regex("""https://image[.]tmdb[.]org/t/p/w[0-9]+/[A-Za-z0-9_-]+[.]jpg""")) }.orEmpty())
}

private fun fromArchive(uri: URI, item: JSONObject, licenses: Set<String>): Boolean =
    (uri.host == "archive.org" || uri.host.endsWith(".archive.org")) &&
        item.optString("license") in licenses && item.optString("credit").isNotBlank()

internal fun directFilm(address: String): Film? {
    val uri = supportedMedia(address.trim()) ?: return null
    val name = uri.path.substringAfterLast('/').take(100)
    return Film("direct-link", name, "Enlace directo", 0, "", uri.toASCIIString(), R.drawable.cuy_logo)
}

internal fun supportedMedia(address: String): URI? {
    val uri = runCatching { validHttpsUri(address) }.getOrNull() ?: return null
    return uri.takeIf { it.path.orEmpty().substringAfterLast('.').lowercase() in playableFormats }
}

internal data class Downloaded(val uri: URI, val bytes: ByteArray) {
    val body get() = bytes.toString(Charsets.UTF_8)
}

internal fun download(
    context: Context,
    address: String,
    limit: Int,
    exactHost: String? = null,
    accept: String = "application/json"
): Downloaded {
    var uri = validHttpsUri(address)
    repeat(4) {
        require(exactHost == null || (uri.host == exactHost && uri.port == -1)) { "Origen del índice inesperado." }
        val request = Request.Builder().url(uri.toString()).header("Accept", accept)
            .header("Cache-Control", "no-cache").build()
        val client = CuyNetwork.client(context).newBuilder().followRedirects(false).build()
        client.newCall(request).execute().use { response ->
            val code = response.code
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = response.header("Location") ?: error("Redirección incompleta.")
                val next = validHttpsUri(uri.resolve(location).toString())
                require(next.host == uri.host && next.port == uri.port) { "Origen de redirección inesperado." }
                uri = next
            } else {
                if (code == 403 || code == 404 || code == 429 || code >= 500) throw java.io.IOException("HTTP $code")
                check(code == 200) { "El servidor respondió con HTTP $code." }
                val body = response.body ?: error("Respuesta vacía.")
                require(body.contentLength() <= limit) { "La respuesta excede el tamaño permitido." }
                return Downloaded(uri, body.byteStream().readBytesWithin(limit))
            }
        }
    }
    error("Demasiadas redirecciones.")
}

private fun InputStream.readTextWithin(limit: Int): String = readBytesWithin(limit).toString(Charsets.UTF_8)

private fun InputStream.readBytesWithin(limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    var count = read(buffer)
    while (count != -1) {
        require(output.size() + count <= limit) { "La fuente excede el tamaño permitido." }
        output.write(buffer, 0, count)
        count = read(buffer)
    }
    return output.toByteArray()
}
