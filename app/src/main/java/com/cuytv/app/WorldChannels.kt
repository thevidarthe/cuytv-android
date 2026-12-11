package com.cuytv.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun WorldChannels(state: ExtensionStoreState, store: ExtensionStoreModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Cerrar países" else "Añadir TV y radio por país") }
    if (!expanded) return
    LaunchedEffect(Unit) { store.checkWhenOpened() }
    val packs = remember(state.available, query) {
        state.available.filter { it.kind.wireName == "worldBroadcast" && normalized(it.name).contains(normalized(query)) }
    }
    OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Buscar país") }, modifier = Modifier.fillMaxWidth())
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(packs, key = { it.kind.id }) { pack ->
            val current = state.installed[pack.kind]?.extension
            val action = when { current == null -> "Añadir"; current.version < pack.version -> "Actualizar"; else -> "Añadido" }
            OutlinedButton(onClick = { store.install(pack.kind) }, enabled = !state.busy && current?.version != pack.version) {
                Text("${pack.name} · $action")
            }
        }
    }
    state.status?.let { Text(it, color = Muted) }
}
