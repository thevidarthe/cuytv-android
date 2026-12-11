package com.cuytv.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray

private data class SourcePlugin(val name: String, val repo: String, val api: Int, val adapted: String)

@Composable
internal fun XuperDirectory(query: String, status: String?, catalog: List<Extension>, card: @Composable (String) -> Unit) {
    val context = LocalContext.current
    val sources = remember(context) {
        val rows = context.assets.open("xuper-directory.json").bufferedReader().use { JSONArray(it.readText()) }
        List(rows.length()) { n ->
            val row = rows.getJSONObject(n)
            SourcePlugin(row.getString("name"), row.getString("repo"), row.getInt("api"), row.optString("adapted"))
        }
    }
    val results = remember(query, sources, catalog) {
        val names = catalog.associate { it.kind.id to it.name }
        sources.filter { normalized(listOf(it.name, it.repo, names[it.adapted].orEmpty()).joinToString(" ")).contains(normalized(query)) }
    }
    var limit by rememberSaveable(query) { mutableIntStateOf(10) }
    Text("Proveedores de Xuper · ${results.size}", style = MaterialTheme.typography.titleMedium)
    status?.let { Text(it, color = Muted) }
    if (results.isEmpty()) Text("Sin resultados.", color = Muted)
    results.take(limit).forEach { source ->
        key(source.repo) {
            if (source.adapted.isNotEmpty()) card(source.adapted)
            else Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(source.name, color = Paper)
                Text("API de Kino ${source.api} · Pendiente de adaptación", color = Muted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (limit < results.size) TextButton(onClick = { limit += 10 }) { Text("Ver más proveedores") }
}
