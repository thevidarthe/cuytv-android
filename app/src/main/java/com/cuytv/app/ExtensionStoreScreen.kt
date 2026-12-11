package com.cuytv.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.Normalizer

private enum class ShopCategory(val title: String) {
    ALL("Todos"), VIDEO("Video"), DOCUMENTARY("Documentales"), AUDIO("Audio"), LIVE("En vivo"), TOOLS("Utilidades")
}

private val ExtensionKind.category: ShopCategory
    get() = when (this) {
        ExtensionKind.ARCHIVE_VIDEO -> ShopCategory.VIDEO
        ExtensionKind.DOCUMENTARIES -> ShopCategory.DOCUMENTARY
        ExtensionKind.ARCHIVE_AUDIO, ExtensionKind.BIBLE_AUDIO, ExtensionKind.CULTURE_AUDIO -> ShopCategory.AUDIO
        ExtensionKind.OWN_SERVER, ExtensionKind.PUBLIC_RADIO, ExtensionKind.PUBLIC_TELEVISION, ExtensionKind.VAMPI_TV, ExtensionKind.PREMIUM_TV -> ShopCategory.LIVE
        ExtensionKind.RESOLVER -> ShopCategory.TOOLS
        else -> if (wireName == "verpelis") ShopCategory.VIDEO else ShopCategory.LIVE
    }

private val ExtensionKind.hasCollection: Boolean
    get() = this == ExtensionKind.ARCHIVE_VIDEO || this == ExtensionKind.ARCHIVE_AUDIO || community

private val ExtensionKind.symbol: String
    get() = when (this) {
        ExtensionKind.ARCHIVE_VIDEO, ExtensionKind.DOCUMENTARIES -> "▶"
        ExtensionKind.ARCHIVE_AUDIO, ExtensionKind.BIBLE_AUDIO, ExtensionKind.PUBLIC_RADIO, ExtensionKind.CULTURE_AUDIO -> "♫"
        ExtensionKind.OWN_SERVER, ExtensionKind.PUBLIC_TELEVISION, ExtensionKind.VAMPI_TV, ExtensionKind.PREMIUM_TV -> "≋"
        ExtensionKind.RESOLVER -> "↗"
        else -> "≋"
    }

internal fun LazyListScope.extensionStore(
    state: ExtensionStoreState,
    model: ExtensionStoreModel,
    onPlayLink: (String) -> Unit,
    onOpenCatalog: (ExtensionKind) -> Unit
) {
    item("shop") {
        ExtensionDirectory(state, model, onPlayLink, onOpenCatalog)
    }
}

@Composable
private fun ExtensionDirectory(
    state: ExtensionStoreState,
    model: ExtensionStoreModel,
    onPlayLink: (String) -> Unit,
    onOpenCatalog: (ExtensionKind) -> Unit
) {
    var directory by rememberSaveable { mutableStateOf("Explorar") }
    var category by rememberSaveable { mutableStateOf(ShopCategory.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var updatesOnly by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.busy) { if (!state.busy) model.checkWhenOpened() }

    val catalog = (state.available + state.installed.values.map { it.extension }).distinctBy { it.kind }
    val search = normalized(query)
    val updates = catalog.filter { available ->
        state.installed[available.kind]?.extension?.version?.let { available.version > it } == true
    }.mapTo(mutableSetOf(), Extension::kind)
    val entries = catalog.filter { available ->
        (directory != "Instalados" || state.installed.containsKey(available.kind)) &&
            (directory != "Instalados" || !updatesOnly || available.kind in updates) &&
            (directory != "Comunidad" || available.kind.community) &&
            (category == ShopCategory.ALL || category == available.kind.category) &&
            normalized(listOf(available.name, available.description, available.kind.category.title)
                .plus(available.aliases).joinToString(" ")).contains(search)
    }.sortedByDescending { directory == "Instalados" && it.kind in updates }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Plugins", fontWeight = FontWeight.ExtraBold, fontSize = 31.sp, color = Paper)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Explorar", "Comunidad", "Xuper", "Instalados").forEach { tab ->
                FilterChip(directory == tab, { directory = tab; category = ShopCategory.ALL; updatesOnly = false }, label = {
                    Text(if (tab == "Instalados") "Instalados (${state.installed.size})" else tab)
                })
            }
        }
        OutlinedTextField(query, { query = it }, label = { Text("Buscar plugins") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
        if (directory == "Xuper") {
            XuperDirectory(query, state.status, catalog) { source ->
                val available = catalog.firstOrNull { it.kind.id == source }
                if (available != null) ExtensionCard(available, state.installed[available.kind], state.busy,
                    model, onPlayLink, onOpenCatalog)
            }
            return@Column
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShopCategory.entries.forEach { type ->
                FilterChip(category == type, { category = type }, label = { Text(type.title) })
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.status?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
        if (directory == "Instalados") {
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { model.refresh() }, enabled = !state.busy) { Text("Buscar actualizaciones") }
                FilterChip(updatesOnly, { updatesOnly = !updatesOnly }, label = { Text("Pendientes (${updates.size})") })
            }
        }
        if (entries.isEmpty() && !state.busy) Text(
            when {
                directory == "Instalados" && state.installed.isEmpty() -> "Tus plugins instalados aparecerán aquí."
                directory == "Instalados" && updatesOnly && updates.isEmpty() -> "Todos tus plugins están al día."
                else -> "Sin resultados."
            },
            color = Muted
        )
        var limit by rememberSaveable(directory, query, category) { mutableIntStateOf(16) }
        entries.take(limit).forEach { available ->
            key(available.kind) {
                ExtensionCard(available, state.installed[available.kind], state.busy, model, onPlayLink, onOpenCatalog)
            }
        }
        if (entries.size > limit) TextButton(onClick = { limit += 16 }) { Text("Ver más plugins") }
    }
}

@Composable
private fun ExtensionCard(
    available: Extension,
    installed: InstalledExtension?,
    busy: Boolean,
    model: ExtensionStoreModel,
    onPlayLink: (String) -> Unit,
    onOpenCatalog: (ExtensionKind) -> Unit
) {
    var configure by rememberSaveable { mutableStateOf(false) }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val canUpdate = installed != null && available.version > installed.extension.version
    val current = installed?.extension ?: available
    val shape = RoundedCornerShape(16.dp)
    Card(shape = shape, modifier = Modifier.fillMaxWidth().border(1.dp, Outline, shape),
        colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(Amber.copy(alpha = 0.12f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center) {
                    Text(current.kind.symbol, color = Amber, fontSize = 23.sp, fontWeight = FontWeight.Medium)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(current.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("${current.kind.category.title} · " + when {
                        installed == null -> "Disponible ${available.version}"
                        canUpdate -> "${current.version} · Actualización ${available.version}"
                        else -> "Instalado ${current.version}"
                    }, color = if (canUpdate) Amber else Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(available.description, color = Muted, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    installed == null || canUpdate -> CuyButton(if (installed == null) "Instalar" else "Actualizar",
                        { model.install(available.kind) }, enabled = !busy)
                    installed.items.isNotEmpty() -> CuyButton("Abrir biblioteca", { onOpenCatalog(current.kind) })
                    current.kind.hasCollection -> CuyButton("Cargar selección",
                        { model.loadIncludedCollection(current.kind) }, enabled = !busy)
                    else -> CuyButton("Abrir", { configure = true }, enabled = !busy)
                }
                if (installed != null) TextButton(onClick = { configure = true }, enabled = !busy) {
                    Text("Gestionar")
                }
            }
        }
    }
    if (installed != null && configure) {
        ExtensionSettings(installed, busy, model, onPlayLink, onDismiss = { configure = false },
            onRemove = { configure = false; confirmRemove = true })
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Quitar ${current.name}") },
            text = { Text("Se eliminará el plugin y su catálogo importado de este dispositivo.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    confirmRemove = false
                    model.remove(current.kind)
                }) { Text("Quitar plugin") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun ExtensionSettings(
    installed: InstalledExtension,
    busy: Boolean,
    model: ExtensionStoreModel,
    onPlayLink: (String) -> Unit,
    onDismiss: () -> Unit,
    onRemove: () -> Unit
) {
    val kind = installed.extension.kind
    val playlistPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source != null) {
            model.importPlaylist(source)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(installed.extension.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (kind == ExtensionKind.RESOLVER) {
                    ResolverForm { address -> onDismiss(); onPlayLink(address) }
                } else if (kind.community) {
                    Text(installed.extension.description)
                } else {
                    CatalogForm(installed, busy) { address -> model.importCatalog(kind, address); onDismiss() }
                    if (kind == ExtensionKind.OWN_SERVER) {
                        CuyButton("Elegir archivo M3U", { playlistPicker.launch(arrayOf("*/*")) },
                            primary = false, enabled = !busy)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        dismissButton = { TextButton(onClick = onRemove, enabled = !busy) { Text("Quitar") } }
    )
}

@Composable
private fun CatalogForm(installed: InstalledExtension, busy: Boolean, onImport: (String) -> Unit) {
    var address by rememberSaveable(installed.endpoint) { mutableStateOf(installed.endpoint) }
    OutlinedTextField(
        address, { address = it }, label = {
            Text(if (installed.extension.kind == ExtensionKind.OWN_SERVER) "URL HTTPS de JSON o M3U"
                else "Catálogo propio (opcional)")
        },
        modifier = Modifier.fillMaxWidth(), singleLine = true
    )
    CuyButton("Importar catálogo", { onImport(address) }, enabled = address.isNotBlank() && !busy)
}

@Composable
private fun ResolverForm(onPlayLink: (String) -> Unit) {
    var address by rememberSaveable { mutableStateOf("") }
    var result by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    OutlinedTextField(address, { address = it; result = "" }, label = { Text("Enlace de video o reproductor HTTPS") },
        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy)
    CuyButton(if (busy) "Buscando…" else "Resolver enlace", {
        busy = true
        scope.launch {
            try {
                val response = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    PlaybackResolver.resolve(context, address, true)
                }
                val stream = response.optJSONArray("streams")?.optJSONObject(0)?.optString("url")
                if (!stream.isNullOrEmpty()) onPlayLink(stream) else result = response.optString("error")
            } finally { busy = false }
        }
    }, enabled = address.isNotBlank() && !busy)
    if (result == "invalid_url") Text("Escribe una dirección HTTPS válida.")
    if (result == "needs_browser") {
        Text("Este reproductor necesita abrirse en su sitio.")
        TextButton(onClick = {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(address.trim()))
                .addCategory(android.content.Intent.CATEGORY_BROWSABLE)
            try { context.startActivity(intent) } catch (_: android.content.ActivityNotFoundException) { result = "no_browser" }
        }) { Text("Abrir en el navegador") }
    }
    if (result == "no_browser") Text("No hay un navegador disponible en este dispositivo.")
}

private val marks = Regex("\\p{M}+")
internal fun normalized(text: String): String = Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
    .replace(marks, "")
